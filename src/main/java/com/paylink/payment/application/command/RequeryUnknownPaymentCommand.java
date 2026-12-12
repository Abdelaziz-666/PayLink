package com.paylink.payment.application.command;

import com.paylink.payment.domain.enums.InteractionOutcome;
import com.paylink.payment.domain.enums.InteractionType;
import com.paylink.payment.domain.model.Payment;
import com.paylink.payment.infrastructure.persistence.BillerInteractionEntity;
import com.paylink.payment.infrastructure.persistence.BillerInteractionJpaRepository;
import com.paylink.payment.infrastructure.persistence.PaymentEntity;
import com.paylink.payment.infrastructure.persistence.PaymentJpaRepository;
import com.paylink.payment.infrastructure.persistence.PaymentPersistenceMapper;
import com.paylink.payment.infrastructure.persistence.PaymentStateHistoryEntity;
import com.paylink.payment.infrastructure.persistence.PaymentStateHistoryJpaRepository;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.event.DomainEvent.PaymentOutcomeEvent;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.AuditLogPort.AuditCommand;
import com.paylink.shared.ports.BillerGatewayPort;
import com.paylink.shared.ports.BillerGatewayPort.BillerDispatchResult;
import com.paylink.shared.ports.BillerGatewayPort.DispatchOutcome;
import com.paylink.shared.ports.WalletOperationsPort;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class RequeryUnknownPaymentCommand implements PaymentCommand {

    private final UUID paymentId;
    private final PaymentJpaRepository paymentRepository;
    private final PaymentStateHistoryJpaRepository historyRepository;
    private final BillerInteractionJpaRepository interactionRepository;
    private final PaymentPersistenceMapper mapper;
    private final BillerGatewayPort billerGatewayPort;
    private final WalletOperationsPort walletOperationsPort;
    private final AuditLogPort auditLogPort;
    private ApplicationEventPublisher eventPublisher;

    public RequeryUnknownPaymentCommand(
            UUID paymentId,
            PaymentJpaRepository paymentRepository,
            PaymentStateHistoryJpaRepository historyRepository,
            BillerInteractionJpaRepository interactionRepository,
            PaymentPersistenceMapper mapper,
            BillerGatewayPort billerGatewayPort,
            WalletOperationsPort walletOperationsPort,
            AuditLogPort auditLogPort
    ) {
        this.paymentId = Objects.requireNonNull(paymentId, "paymentId is required");
        this.paymentRepository = paymentRepository;
        this.historyRepository = historyRepository;
        this.interactionRepository = interactionRepository;
        this.mapper = mapper;
        this.billerGatewayPort = billerGatewayPort;
        this.walletOperationsPort = walletOperationsPort;
        this.auditLogPort = auditLogPort;
    }

    /** Optional: lets the command announce the final outcome (used by the notification module). */
    public RequeryUnknownPaymentCommand withEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
        return this;
    }

    @Override
    public String commandName() {
        return "REQUERY_UNKNOWN_PAYMENT:" + paymentId;
    }

    @Override
    public void execute() {
        PaymentEntity entity = paymentRepository.findById(paymentId).orElse(null);
        if (entity == null || entity.getState() != PaymentStatus.UNKNOWN) {
            return;
        }

        List<PaymentStateHistoryEntity> history = historyRepository
                .findByPaymentIdOrderByChangedAtAsc(paymentId);
        Payment payment = mapper.toDomain(entity, history);

        if (!payment.canRetry()) {
            return;
        }

        int attemptNumber = interactionRepository.countByPaymentId(paymentId) + 1;
        String requestReference = payment.getPaymentReference() + "-ATT-" + attemptNumber;
        Instant sentAt = Instant.now();

        BillerDispatchResult result = billerGatewayPort.requeryPayment(
                payment.getBillerId(),
                payment.getPaymentReference(),
                payment.getBillerTxRef()
        );
        Instant respondedAt = Instant.now();

        interactionRepository.save(
                new BillerInteractionEntity(
                        payment.getPaymentId(),
                        attemptNumber,
                        InteractionType.UNKNOWN_REQUERY,
                        requestReference,
                        result.responseCode(),
                        result.responseMessage(),
                        result.billerTxRef(),
                        mapOutcome(result.outcome()),
                        sentAt,
                        respondedAt
                )
        );

        if (result.outcome() == DispatchOutcome.SUCCESS) {
            if (result.billerTxRef() != null) {
                payment.assignBillerTxRef(result.billerTxRef());
            }
            payment.transitionTo(PaymentStatus.COMPLETED, "Confirmed on unknown payment requery", respondedAt);
            walletOperationsPort.captureHold(
                    payment.getHoldId(),
                    payment.getPaymentId(),
                    payment.getPrincipalAmount(),
                    payment.getFeeAmount(),
                    payment.getAgentId(),
                    payment.getCommissionAmount(),
                    payment.getPaymentReference()
            );
            persistState(payment, entity);
            auditLogPort.record(
                    new AuditCommand(
                            null,
                            null,
                            "SYSTEM",
                            "UNKNOWN_REQUERY_COMPLETED",
                            "PAYMENT",
                            payment.getPaymentId(),
                            payment.getTotalAmount(),
                            Map.of("state", PaymentStatus.UNKNOWN.name()),
                            Map.of("state", PaymentStatus.COMPLETED.name()),
                            "Requery attempt #" + attemptNumber + " confirmed settlement"
                    )
            );
            publishOutcome(payment, PaymentStatus.COMPLETED, "Confirmed on unknown payment requery", respondedAt);
            return;
        }

        if (result.outcome() == DispatchOutcome.FAILURE) {
            String reason = result.responseMessage() != null
                    ? result.responseMessage()
                    : "Biller confirmed failure on requery";
            payment.transitionTo(PaymentStatus.FAILED, reason, respondedAt);
            walletOperationsPort.releaseHold(
                    payment.getHoldId(),
                    payment.getPaymentId(),
                    payment.getPaymentReference()
            );
            payment.transitionTo(
                    PaymentStatus.REFUNDED,
                    "Held funds released after confirmed biller failure",
                    respondedAt
            );
            persistState(payment, entity);
            auditLogPort.record(
                    new AuditCommand(
                            null,
                            null,
                            "SYSTEM",
                            "UNKNOWN_REQUERY_REFUNDED",
                            "PAYMENT",
                            payment.getPaymentId(),
                            payment.getTotalAmount(),
                            Map.of("state", PaymentStatus.UNKNOWN.name()),
                            Map.of("state", PaymentStatus.REFUNDED.name()),
                            reason
                    )
            );
            publishOutcome(payment, PaymentStatus.FAILED, reason, respondedAt);
            return;
        }

        payment.recordUnknownRequeryAttempt(respondedAt);
        persistState(payment, entity);

        if (!payment.canRetry()) {
            auditLogPort.record(
                    new AuditCommand(
                            null,
                            null,
                            "SYSTEM",
                            "UNKNOWN_REQUERY_EXHAUSTED",
                            "PAYMENT",
                            payment.getPaymentId(),
                            payment.getTotalAmount(),
                            Map.of("retryCount", payment.getRetryCount() - 1),
                            Map.of("retryCount", payment.getRetryCount(), "state", PaymentStatus.UNKNOWN.name()),
                            "Exhausted " + Payment.MAX_UNKNOWN_RETRIES
                                    + " requery attempts; escalated for manual reconciliation"
                    )
            );
        }
    }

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

    private void persistState(Payment payment, PaymentEntity entity) {
        mapper.syncMutableFields(payment, entity);
        paymentRepository.saveAndFlush(entity);
        List<PaymentStateHistoryEntity> newRows = mapper.toNewHistoryEntities(payment);
        if (!newRows.isEmpty()) {
            historyRepository.saveAll(newRows);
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
}