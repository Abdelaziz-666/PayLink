package com.paylink.payment.application;

import com.paylink.payment.domain.model.Payment;
import com.paylink.payment.infrastructure.persistence.PaymentEntity;
import com.paylink.payment.infrastructure.persistence.PaymentJpaRepository;
import com.paylink.payment.infrastructure.persistence.PaymentPersistenceMapper;
import com.paylink.payment.infrastructure.persistence.PaymentStateHistoryEntity;
import com.paylink.payment.infrastructure.persistence.PaymentStateHistoryJpaRepository;
import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.event.DomainEvent.PaymentOutcomeEvent;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AccountCompliancePort;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.AuditLogPort.AuditCommand;
import com.paylink.shared.ports.PaymentReconciliationPort;
import com.paylink.shared.ports.WalletOperationsPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class PaymentReconciliationService implements PaymentReconciliationPort {

    private final PaymentJpaRepository paymentRepository;
    private final PaymentStateHistoryJpaRepository historyRepository;
    private final PaymentPersistenceMapper mapper;
    private final WalletOperationsPort walletOperationsPort;
    private final AccountCompliancePort compliancePort;
    private final AuditLogPort auditLogPort;
    private ApplicationEventPublisher eventPublisher;

    public PaymentReconciliationService(
            PaymentJpaRepository paymentRepository,
            PaymentStateHistoryJpaRepository historyRepository,
            PaymentPersistenceMapper mapper,
            WalletOperationsPort walletOperationsPort,
            AccountCompliancePort compliancePort,
            AuditLogPort auditLogPort
    ) {
        this.paymentRepository = paymentRepository;
        this.historyRepository = historyRepository;
        this.mapper = mapper;
        this.walletOperationsPort = walletOperationsPort;
        this.compliancePort = compliancePort;
        this.auditLogPort = auditLogPort;
    }

    @Autowired(required = false)
    public void setEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentSnapshot> findPaymentsForReconciliation(
            UUID billerId,
            Instant windowStartInclusive,
            Instant windowEndExclusive,
            Collection<String> externalReferences
    ) {
        Objects.requireNonNull(billerId, "billerId is required");
        Objects.requireNonNull(windowStartInclusive, "windowStartInclusive is required");
        Objects.requireNonNull(windowEndExclusive, "windowEndExclusive is required");

        Map<UUID, PaymentEntity> byId = new LinkedHashMap<>();
        for (PaymentEntity entity : paymentRepository
                .findByBillerIdAndOccurredAtGreaterThanEqualAndOccurredAtLessThan(
                        billerId, windowStartInclusive, windowEndExclusive)) {
            byId.put(entity.getPaymentId(), entity);
        }

        if (externalReferences != null && !externalReferences.isEmpty()) {
            List<String> refs = externalReferences.stream()
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(s -> !s.isBlank())
                    .distinct()
                    .toList();
            if (!refs.isEmpty()) {
                for (PaymentEntity entity : paymentRepository.findByBillerIdAndPaymentReferenceIn(billerId, refs)) {
                    byId.putIfAbsent(entity.getPaymentId(), entity);
                }
                for (PaymentEntity entity : paymentRepository.findByBillerIdAndBillerTxRefIn(billerId, refs)) {
                    byId.putIfAbsent(entity.getPaymentId(), entity);
                }
            }
        }

        return byId.values().stream()
                .map(e -> new PaymentSnapshot(
                        e.getPaymentId(),
                        e.getPaymentReference(),
                        e.getBillerTxRef(),
                        e.getCustomerId(),
                        e.getAgentId(),
                        e.getState(),
                        Money.ofEgp(e.getPrincipalAmountEgp()),
                        Money.ofEgp(e.getFeeAmountEgp()),
                        Money.ofEgp(e.getCommissionAmountEgp()),
                        Money.ofEgp(e.getTotalAmountEgp()),
                        e.getOccurredAt()
                ))
                .toList();
    }

    @Override
    @Transactional
    public boolean resolveUnknownToCompleted(
            UUID paymentId,
            String billerTxRef,
            String reason,
            Instant resolvedAt
    ) {
        PaymentEntity entity = paymentRepository.findById(paymentId).orElse(null);
        if (entity == null || entity.getState() != PaymentStatus.UNKNOWN) {
            return false;
        }

        Instant timestamp = resolvedAt != null ? resolvedAt : Instant.now();
        List<PaymentStateHistoryEntity> history = historyRepository.findByPaymentIdOrderByChangedAtAsc(paymentId);
        Payment payment = mapper.toDomain(entity, history);

        if (billerTxRef != null && !billerTxRef.isBlank() && (payment.getBillerTxRef() == null || payment.getBillerTxRef().isBlank())) {
            payment.assignBillerTxRef(billerTxRef.trim());
        }

        String transitionReason = (reason != null && !reason.isBlank())
                ? reason
                : "Confirmed in biller daily settlement file during reconciliation";
        payment.transitionTo(PaymentStatus.COMPLETED, transitionReason, timestamp);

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
        evaluateCustomerUpgradeIfApplicable(payment);

        auditLogPort.record(new AuditCommand(
                null,
                null,
                "SYSTEM",
                "RECONCILIATION_UNKNOWN_COMPLETED",
                "PAYMENT",
                payment.getPaymentId(),
                payment.getTotalAmount(),
                Map.of("state", PaymentStatus.UNKNOWN.name()),
                Map.of("state", PaymentStatus.COMPLETED.name()),
                transitionReason
        ));

        publishOutcome(payment, PaymentStatus.COMPLETED, transitionReason, timestamp);
        return true;
    }

    @Override
    @Transactional
    public boolean resolveUnknownToFailedAndReleaseHold(
            UUID paymentId,
            String reason,
            Instant resolvedAt
    ) {
        PaymentEntity entity = paymentRepository.findById(paymentId).orElse(null);
        if (entity == null || entity.getState() != PaymentStatus.UNKNOWN) {
            return false;
        }

        Instant timestamp = resolvedAt != null ? resolvedAt : Instant.now();
        List<PaymentStateHistoryEntity> history = historyRepository.findByPaymentIdOrderByChangedAtAsc(paymentId);
        Payment payment = mapper.toDomain(entity, history);

        String failureReason = (reason != null && !reason.isBlank())
                ? reason
                : "Absent from biller complete daily settlement file during reconciliation";
        payment.transitionTo(PaymentStatus.FAILED, failureReason, timestamp);

        walletOperationsPort.releaseHold(
                payment.getHoldId(),
                payment.getPaymentId(),
                payment.getPaymentReference()
        );
        payment.transitionTo(
                PaymentStatus.REFUNDED,
                "Held funds released after absence from complete daily settlement file",
                timestamp
        );

        syncAndFlush(payment, entity);

        auditLogPort.record(new AuditCommand(
                null,
                null,
                "SYSTEM",
                "RECONCILIATION_UNKNOWN_REFUNDED",
                "PAYMENT",
                payment.getPaymentId(),
                payment.getTotalAmount(),
                Map.of("state", PaymentStatus.UNKNOWN.name()),
                Map.of("state", PaymentStatus.REFUNDED.name()),
                failureReason
        ));

        publishOutcome(payment, PaymentStatus.FAILED, failureReason, timestamp);
        return true;
    }

    private void syncAndFlush(Payment payment, PaymentEntity entity) {
        mapper.syncMutableFields(payment, entity);
        paymentRepository.saveAndFlush(entity);
        List<PaymentStateHistoryEntity> newRows = mapper.toNewHistoryEntities(payment);
        if (!newRows.isEmpty()) {
            historyRepository.saveAll(newRows);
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
}
