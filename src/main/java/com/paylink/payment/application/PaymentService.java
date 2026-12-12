package com.paylink.payment.application;

import com.paylink.payment.domain.enums.InteractionOutcome;
import com.paylink.payment.domain.enums.InteractionType;
import com.paylink.payment.domain.exception.IdempotencyConflictException;
import com.paylink.payment.domain.exception.PaymentRejectedException;
import com.paylink.payment.domain.model.Payment;
import com.paylink.payment.infrastructure.persistence.BillerInteractionEntity;
import com.paylink.payment.infrastructure.persistence.BillerInteractionJpaRepository;
import com.paylink.payment.infrastructure.persistence.PaymentEntity;
import com.paylink.payment.infrastructure.persistence.PaymentJpaRepository;
import com.paylink.payment.infrastructure.persistence.PaymentPersistenceMapper;
import com.paylink.payment.infrastructure.persistence.PaymentStateHistoryEntity;
import com.paylink.payment.infrastructure.persistence.PaymentStateHistoryJpaRepository;
import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import com.paylink.shared.domain.event.DomainEvent.PaymentOutcomeEvent;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AccountCompliancePort;
import com.paylink.shared.ports.AccountCompliancePort.CustomerTierSnapshot;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.AuditLogPort.AuditCommand;
import com.paylink.shared.ports.BillerGatewayPort;
import com.paylink.shared.ports.BillerGatewayPort.BillerDispatchCommand;
import com.paylink.shared.ports.BillerGatewayPort.BillerDispatchResult;
import com.paylink.shared.ports.BillerGatewayPort.DispatchOutcome;
import com.paylink.shared.ports.FeeCalculatorPort;
import com.paylink.shared.ports.FeeCalculatorPort.FeeCalculationResult;
import com.paylink.shared.ports.FraudCheckPort;
import com.paylink.shared.ports.FraudCheckPort.FraudCheckCommand;
import com.paylink.shared.ports.FraudCheckPort.FraudCheckResult;
import com.paylink.shared.ports.WalletOperationsPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

@Service
public class PaymentService {

    private static final List<PaymentStatus> DAILY_LIMIT_COUNTED_STATES = List.of(
            PaymentStatus.FUNDS_HELD,
            PaymentStatus.SENT_TO_BILLER,
            PaymentStatus.COMPLETED,
            PaymentStatus.UNKNOWN
    );

    private final PaymentJpaRepository paymentRepository;
    private final PaymentStateHistoryJpaRepository historyRepository;
    private final BillerInteractionJpaRepository interactionRepository;
    private final PaymentPersistenceMapper mapper;
    private final AccountCompliancePort compliancePort;
    private final FraudCheckPort fraudCheckPort;
    private final FeeCalculatorPort feeCalculatorPort;
    private final WalletOperationsPort walletOperationsPort;
    private final BillerGatewayPort billerGatewayPort;
    private final AuditLogPort auditLogPort;
    private ApplicationEventPublisher eventPublisher;

    public PaymentService(
            PaymentJpaRepository paymentRepository,
            PaymentStateHistoryJpaRepository historyRepository,
            BillerInteractionJpaRepository interactionRepository,
            PaymentPersistenceMapper mapper,
            AccountCompliancePort compliancePort,
            FraudCheckPort fraudCheckPort,
            FeeCalculatorPort feeCalculatorPort,
            WalletOperationsPort walletOperationsPort,
            BillerGatewayPort billerGatewayPort,
            AuditLogPort auditLogPort
    ) {
        this.paymentRepository = paymentRepository;
        this.historyRepository = historyRepository;
        this.interactionRepository = interactionRepository;
        this.mapper = mapper;
        this.compliancePort = compliancePort;
        this.fraudCheckPort = fraudCheckPort;
        this.feeCalculatorPort = feeCalculatorPort;
        this.walletOperationsPort = walletOperationsPort;
        this.billerGatewayPort = billerGatewayPort;
        this.auditLogPort = auditLogPort;
    }

    /** Optional: when no publisher is set (for example in unit tests) no events are published. */
    @Autowired(required = false)
    public void setEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @Transactional(noRollbackFor = PaymentRejectedException.class)
    public PaymentExecutionResult executePayment(ExecutePaymentCommand command) {
        validateCommand(command);

        String requestHash = computeRequestHash(command);
        Optional<PaymentEntity> existingOpt = paymentRepository.findByIdempotencyKey(command.idempotencyKey().trim());
        if (existingOpt.isPresent()) {
            PaymentEntity existing = existingOpt.get();
            if (!existing.getRequestHash().equals(requestHash)) {
                throw new IdempotencyConflictException(command.idempotencyKey());
            }
            List<PaymentStateHistoryEntity> history = historyRepository
                    .findByPaymentIdOrderByChangedAtAsc(existing.getPaymentId());
            return new PaymentExecutionResult(mapper.toDomain(existing, history), true);
        }

        Instant now = Instant.now();
        boolean isAgentAssisted = command.channel() == PaymentChannel.AGENT_TERMINAL;

        verifyActorsAndLimits(command, now);

        FeeCalculationResult feeResult = feeCalculatorPort.calculate(
                command.billerId(),
                command.serviceId(),
                command.principalAmount(),
                isAgentAssisted,
                now
        );

        Money totalAmount = command.principalAmount().add(feeResult.feeAmount());
        FraudCheckResult fraudResult = fraudCheckPort.evaluate(
                new FraudCheckCommand(command.initiatedByUserId(), command.customerId(), totalAmount)
        );
        String paymentReference = generatePaymentReference();

        if (!fraudResult.allowed()) {
            Payment rejectedPayment = Payment.initiate(
                    paymentReference,
                    command.idempotencyKey().trim(),
                    requestHash,
                    command.customerId(),
                    command.initiatedByUserId(),
                    command.agentId(),
                    null,
                    command.billerId(),
                    command.serviceId(),
                    command.inquiryId(),
                    feeResult.appliedPromotionId(),
                    command.channel(),
                    command.cashCollected(),
                    command.billerAccountRef().trim(),
                    command.inputPayload(),
                    command.principalAmount(),
                    feeResult.feeAmount(),
                    feeResult.commissionAmount(),
                    now
            );
            String reason = fraudResult.rejectionReason() != null
                    ? fraudResult.rejectionReason()
                    : "Payment rejected by fraud policy";
            rejectedPayment.transitionTo(PaymentStatus.REJECTED, reason, now);
            persistNewPayment(rejectedPayment);
            recordAudit(
                    command.initiatedByUserId(),
                    "PAYMENT_REJECTED",
                    rejectedPayment.getPaymentId(),
                    rejectedPayment.getTotalAmount(),
                    Map.of("state", PaymentStatus.INITIATED.name()),
                    Map.of("state", PaymentStatus.REJECTED.name()),
                    reason
            );
            throw new PaymentRejectedException(reason);
        }

        UUID fundingWalletId = resolveFundingWallet(command, isAgentAssisted);
        Payment payment = Payment.initiate(
                paymentReference,
                command.idempotencyKey().trim(),
                requestHash,
                command.customerId(),
                command.initiatedByUserId(),
                command.agentId(),
                fundingWalletId,
                command.billerId(),
                command.serviceId(),
                command.inquiryId(),
                feeResult.appliedPromotionId(),
                command.channel(),
                command.cashCollected(),
                command.billerAccountRef().trim(),
                command.inputPayload(),
                command.principalAmount(),
                feeResult.feeAmount(),
                feeResult.commissionAmount(),
                now
        );

        UUID holdId = walletOperationsPort.placeHold(
                fundingWalletId,
                payment.getTotalAmount(),
                payment.getPaymentReference(),
                payment.getIdempotencyKey()
        );
        payment.attachHold(holdId);
        payment.transitionTo(PaymentStatus.FUNDS_HELD, "Funds held prior to biller dispatch", now);
        PaymentEntity entity = persistNewPayment(payment);
        recordAudit(
                command.initiatedByUserId(),
                "HOLD_PLACED",
                payment.getPaymentId(),
                payment.getTotalAmount(),
                Map.of("state", PaymentStatus.INITIATED.name()),
                Map.of("state", PaymentStatus.FUNDS_HELD.name(), "holdId", holdId.toString()),
                "Funds reserved for payment " + payment.getPaymentReference()
        );

        Instant dispatchTime = Instant.now();
        payment.transitionTo(PaymentStatus.SENT_TO_BILLER, "Dispatched to biller gateway", dispatchTime);
        syncAndFlush(payment, entity);

        String requestReference = payment.getPaymentReference() + "-ATT-1";
        BillerDispatchResult dispatchResult = billerGatewayPort.dispatchPayment(
                new BillerDispatchCommand(
                        payment.getPaymentId(),
                        payment.getPaymentReference(),
                        requestReference,
                        payment.getBillerId(),
                        command.serviceCode(),
                        payment.getBillerAccountRef(),
                        payment.getInputPayload(),
                        payment.getPrincipalAmount()
                )
        );
        Instant respondedAt = Instant.now();

        interactionRepository.save(
                new BillerInteractionEntity(
                        payment.getPaymentId(),
                        1,
                        InteractionType.INITIAL_DISPATCH,
                        requestReference,
                        dispatchResult.responseCode(),
                        dispatchResult.responseMessage(),
                        dispatchResult.billerTxRef(),
                        mapOutcome(dispatchResult.outcome()),
                        dispatchTime,
                        respondedAt
                )
        );

        handleDispatchOutcome(payment, entity, dispatchResult, respondedAt);
        return new PaymentExecutionResult(payment, false);
    }

    private void handleDispatchOutcome(
            Payment payment,
            PaymentEntity entity,
            BillerDispatchResult result,
            Instant respondedAt
    ) {
        switch (result.outcome()) {
            case SUCCESS -> {
                payment.assignBillerTxRef(result.billerTxRef());
                payment.transitionTo(PaymentStatus.COMPLETED, "Payment confirmed by biller", respondedAt);
                walletOperationsPort.captureHold(
                        payment.getHoldId(),
                        payment.getPaymentId(),
                        payment.getPrincipalAmount(),
                        payment.getFeeAmount(),
                        payment.getAgentId(),
                        payment.getCommissionAmount(),
                        payment.getPaymentReference()
                );
                syncAndFlush(payment, entity);
                recordAudit(
                        payment.getInitiatedByUserId(),
                        "PAYMENT_COMPLETED",
                        payment.getPaymentId(),
                        payment.getTotalAmount(),
                        Map.of("state", PaymentStatus.SENT_TO_BILLER.name()),
                        Map.of("state", PaymentStatus.COMPLETED.name()),
                        "Captured hold for completed payment " + payment.getPaymentReference()
                );
                evaluateCustomerUpgradeIfApplicable(payment);
                publishOutcome(payment, PaymentStatus.COMPLETED, "Payment confirmed by biller", respondedAt);
            }
            case FAILURE -> {
                String reason = result.responseMessage() != null
                        ? result.responseMessage()
                        : "Biller rejected payment";
                payment.transitionTo(PaymentStatus.FAILED, reason, respondedAt);
                walletOperationsPort.releaseHold(
                        payment.getHoldId(),
                        payment.getPaymentId(),
                        payment.getPaymentReference()
                );
                payment.transitionTo(
                        PaymentStatus.REFUNDED,
                        "Held funds released following biller refusal",
                        respondedAt
                );
                syncAndFlush(payment, entity);
                recordAudit(
                        payment.getInitiatedByUserId(),
                        "PAYMENT_FAILED_HOLD_RELEASED",
                        payment.getPaymentId(),
                        payment.getTotalAmount(),
                        Map.of("state", PaymentStatus.SENT_TO_BILLER.name()),
                        Map.of("state", PaymentStatus.REFUNDED.name()),
                        reason
                );
                publishOutcome(payment, PaymentStatus.FAILED, reason, respondedAt);
            }
            case TIMEOUT -> {
                String reason = result.responseMessage() != null
                        ? "Biller timeout: " + result.responseMessage()
                        : "Biller gateway timeout";
                payment.transitionTo(PaymentStatus.UNKNOWN, reason, respondedAt);
                syncAndFlush(payment, entity);
                recordAudit(
                        payment.getInitiatedByUserId(),
                        "PAYMENT_TIMEOUT_UNKNOWN",
                        payment.getPaymentId(),
                        payment.getTotalAmount(),
                        Map.of("state", PaymentStatus.SENT_TO_BILLER.name()),
                        Map.of("state", PaymentStatus.UNKNOWN.name()),
                        "Funds remain held pending scheduled unknown requeries"
                );
            }
            case ASYNC_ACCEPTED -> {
                payment.assignBillerTxRef(result.billerTxRef());
                payment.assignCallbackDeadline(respondedAt.plus(Duration.ofMinutes(5)));
                syncAndFlush(payment, entity);
                recordAudit(
                        payment.getInitiatedByUserId(),
                        "PAYMENT_ASYNC_ACCEPTED",
                        payment.getPaymentId(),
                        payment.getTotalAmount(),
                        Map.of("state", PaymentStatus.SENT_TO_BILLER.name()),
                        Map.of("state", PaymentStatus.SENT_TO_BILLER.name()),
                        "Accepted asynchronously by biller; awaiting callback"
                );
            }
        }
    }

    private void evaluateCustomerUpgradeIfApplicable(Payment payment) {
        if (payment.getCustomerId() == null) {
            return;
        }
        long completedCount = paymentRepository.countByCustomerIdAndState(
                payment.getCustomerId(),
                PaymentStatus.COMPLETED
        );
        long nonAppCount = paymentRepository.countByCustomerIdAndStateAndChannelNot(
                payment.getCustomerId(),
                PaymentStatus.COMPLETED,
                PaymentChannel.APP
        );
        compliancePort.evaluateUpgradeAfterCompletedPayment(
                payment.getCustomerId(),
                completedCount,
                nonAppCount == 0
        );
    }

    private void verifyActorsAndLimits(ExecutePaymentCommand command, Instant now) {
        if (compliancePort.isUserBlocked(command.initiatedByUserId())) {
            throw new PaymentRejectedException("Initiating user account is blocked or temporarily restricted");
        }
        if (command.customerId() != null && !command.customerId().equals(command.initiatedByUserId())
                && compliancePort.isUserBlocked(command.customerId())) {
            throw new PaymentRejectedException("Customer account is blocked or temporarily restricted");
        }
        if (command.channel() == PaymentChannel.AGENT_TERMINAL && !compliancePort.isAgentActive(command.agentId())) {
            throw new PaymentRejectedException("Agent account is not active");
        }

        if (command.customerId() != null) {
            CustomerTierSnapshot tier = compliancePort.getCustomerTierSnapshot(command.customerId());
            if (tier != null) {
                if (command.principalAmount().isLessThan(tier.minPaymentAmount())) {
                    throw new PaymentRejectedException(
                            "Payment amount is below minimum allowed " + tier.minPaymentAmount().amount() + " EGP"
                    );
                }
                if (command.principalAmount().isGreaterThan(tier.maxSinglePayment())) {
                    throw new PaymentRejectedException(
                            "Payment amount exceeds single transaction limit of "
                                    + tier.maxSinglePayment().amount() + " EGP"
                    );
                }
                ZoneId zone = ZoneId.of(
                        tier.dailyLimitTimezone() != null ? tier.dailyLimitTimezone() : "Africa/Cairo"
                );
                Instant dayStart = LocalDate.now(zone).atStartOfDay(zone).toInstant();
                BigDecimal rawSpent = paymentRepository.sumCustomerPrincipalSince(
                        command.customerId(),
                        dayStart,
                        DAILY_LIMIT_COUNTED_STATES
                );
                Money spentToday = Money.ofEgp(rawSpent != null ? rawSpent : BigDecimal.ZERO);
                if (spentToday.add(command.principalAmount()).isGreaterThan(tier.dailyPaymentLimit())) {
                    compliancePort.recordLimitBreachAndEvaluateUpgrade(command.customerId());
                    throw new PaymentRejectedException(
                            "Daily payment limit of " + tier.dailyPaymentLimit().amount() + " EGP exceeded"
                    );
                }
            }
        }
    }

    /**
     * Tells the rest of the system that the payment reached a final outcome (COMPLETED or FAILED).
     * Listeners such as the notification module react after this transaction commits.
     */
    private void publishOutcome(Payment payment, PaymentStatus outcome, String reason, Instant at) {
        if (eventPublisher == null) {
            return;
        }
        eventPublisher.publishEvent(new PaymentOutcomeEvent(
                payment.getPaymentId(),
                payment.getPaymentReference(),
                payment.getCustomerId(),
                outcome,
                payment.getTotalAmount(),
                reason,
                at
        ));
    }

    private UUID resolveFundingWallet(ExecutePaymentCommand command, boolean isAgentAssisted) {
        if (isAgentAssisted) {
            return walletOperationsPort.getActiveAgentFloatWalletId(command.agentId());
        }
        return walletOperationsPort.getActiveCustomerWalletId(command.customerId());
    }

    private PaymentEntity persistNewPayment(Payment payment) {
        PaymentEntity entity = mapper.toNewEntity(payment);
        PaymentEntity saved = paymentRepository.saveAndFlush(entity);
        persistPendingHistory(payment);
        return saved;
    }

    private void syncAndFlush(Payment payment, PaymentEntity entity) {
        mapper.syncMutableFields(payment, entity);
        paymentRepository.saveAndFlush(entity);
        persistPendingHistory(payment);
    }

    private void persistPendingHistory(Payment payment) {
        List<PaymentStateHistoryEntity> newRows = mapper.toNewHistoryEntities(payment);
        if (!newRows.isEmpty()) {
            historyRepository.saveAll(newRows);
        }
    }

    private void recordAudit(
            UUID actorUserId,
            String actionType,
            UUID paymentId,
            Money amount,
            Map<String, Object> oldValue,
            Map<String, Object> newValue,
            String reason
    ) {
        auditLogPort.record(
                new AuditCommand(
                        actorUserId,
                        null,
                        "USER",
                        actionType,
                        "PAYMENT",
                        paymentId,
                        amount,
                        oldValue,
                        newValue,
                        reason
                )
        );
    }

    private void validateCommand(ExecutePaymentCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("Payment command must not be null");
        }
        if (command.idempotencyKey() == null || command.idempotencyKey().isBlank()) {
            throw new IllegalArgumentException("Idempotency key is required");
        }
        if (command.initiatedByUserId() == null) {
            throw new IllegalArgumentException("Initiating user ID is required");
        }
        if (command.billerId() == null || command.serviceId() == null) {
            throw new IllegalArgumentException("Biller ID and Service ID are required");
        }
        if (command.serviceCode() == null || command.serviceCode().isBlank()) {
            throw new IllegalArgumentException("Service code is required");
        }
        if (command.channel() == null) {
            throw new IllegalArgumentException("Payment channel is required");
        }
        if (command.channel() == PaymentChannel.APP && command.customerId() == null) {
            throw new IllegalArgumentException("Customer ID is required for APP payments");
        }
        if (command.channel() == PaymentChannel.AGENT_TERMINAL && command.agentId() == null) {
            throw new IllegalArgumentException("Agent ID is required for AGENT_TERMINAL payments");
        }
        if (command.billerAccountRef() == null || command.billerAccountRef().isBlank()) {
            throw new IllegalArgumentException("Biller account reference is required");
        }
        if (command.principalAmount() == null || !command.principalAmount().isPositive()) {
            throw new IllegalArgumentException("Principal amount must be greater than zero");
        }
    }

    private InteractionOutcome mapOutcome(DispatchOutcome outcome) {
        return switch (outcome) {
            case SUCCESS -> InteractionOutcome.SUCCESS;
            case FAILURE -> InteractionOutcome.FAILURE;
            case TIMEOUT -> InteractionOutcome.TIMEOUT;
            case ASYNC_ACCEPTED -> InteractionOutcome.UNKNOWN;
        };
    }

    private String generatePaymentReference() {
        return "PAY-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }

    public static String computeRequestHash(ExecutePaymentCommand command) {
        Map<String, String> sortedPayload = command.inputPayload() != null
                ? new TreeMap<>(command.inputPayload())
                : Map.of();

        String canonical = String.join(
                "|",
                String.valueOf(command.customerId()),
                String.valueOf(command.initiatedByUserId()),
                String.valueOf(command.agentId()),
                String.valueOf(command.billerId()),
                String.valueOf(command.serviceId()),
                String.valueOf(command.channel()),
                String.valueOf(command.cashCollected()),
                command.billerAccountRef() != null ? command.billerAccountRef().trim() : "",
                command.principalAmount() != null ? command.principalAmount().amount().toPlainString() : "",
                sortedPayload.toString()
        );
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    public record ExecutePaymentCommand(
            String idempotencyKey,
            UUID customerId,
            UUID initiatedByUserId,
            UUID agentId,
            UUID billerId,
            UUID serviceId,
            String serviceCode,
            UUID inquiryId,
            PaymentChannel channel,
            boolean cashCollected,
            String billerAccountRef,
            Map<String, String> inputPayload,
            Money principalAmount
    ) {
    }

    public record PaymentExecutionResult(
            Payment payment,
            boolean replayed
    ) {
    }
}