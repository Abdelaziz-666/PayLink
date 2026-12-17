package com.paylink.payment.application;

import com.paylink.payment.domain.model.Payment;
import com.paylink.payment.infrastructure.persistence.PaymentEntity;
import com.paylink.payment.infrastructure.persistence.PaymentJpaRepository;
import com.paylink.payment.infrastructure.persistence.PaymentPersistenceMapper;
import com.paylink.payment.infrastructure.persistence.PaymentStateHistoryEntity;
import com.paylink.payment.infrastructure.persistence.PaymentStateHistoryJpaRepository;
import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.event.DomainEvent.ExternalPaymentResolutionEvent;
import com.paylink.shared.domain.event.DomainEvent.PaymentOutcomeEvent;
import com.paylink.shared.ports.AccountCompliancePort;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.AuditLogPort.AuditCommand;
import com.paylink.shared.ports.WalletOperationsPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
public class PaymentCallbackResolutionListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentCallbackResolutionListener.class);

    private final PaymentJpaRepository paymentRepository;
    private final PaymentStateHistoryJpaRepository historyRepository;
    private final PaymentPersistenceMapper mapper;
    private final WalletOperationsPort walletOperationsPort;
    private final AccountCompliancePort compliancePort;
    private final AuditLogPort auditLogPort;
    private final ApplicationEventPublisher eventPublisher;

    public PaymentCallbackResolutionListener(
            PaymentJpaRepository paymentRepository,
            PaymentStateHistoryJpaRepository historyRepository,
            PaymentPersistenceMapper mapper,
            WalletOperationsPort walletOperationsPort,
            AccountCompliancePort compliancePort,
            AuditLogPort auditLogPort,
            ApplicationEventPublisher eventPublisher
    ) {
        this.paymentRepository = paymentRepository;
        this.historyRepository = historyRepository;
        this.mapper = mapper;
        this.walletOperationsPort = walletOperationsPort;
        this.compliancePort = compliancePort;
        this.auditLogPort = auditLogPort;
        this.eventPublisher = eventPublisher;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onExternalResolution(ExternalPaymentResolutionEvent event) {
        if (event.paymentReference() == null || event.paymentReference().isBlank()) {
            return;
        }
        PaymentEntity entity = paymentRepository.findByPaymentReference(event.paymentReference()).orElse(null);
        if (entity == null) {
            return;
        }
        if (entity.getState() != PaymentStatus.SENT_TO_BILLER && entity.getState() != PaymentStatus.UNKNOWN) {
            return;
        }

        Instant timestamp = event.occurredAt() != null ? event.occurredAt() : Instant.now();
        List<PaymentStateHistoryEntity> history = historyRepository.findByPaymentIdOrderByChangedAtAsc(entity.getPaymentId());
        Payment payment = mapper.toDomain(entity, history);
        String previousState = payment.getState().name();

        if (event.resolvedStatus() == PaymentStatus.COMPLETED) {
            if (event.billerTxRef() != null && !event.billerTxRef().isBlank()) {
                payment.assignBillerTxRef(event.billerTxRef());
            }
            String reason = event.reason() != null ? event.reason() : "Confirmed via async biller callback";
            payment.transitionTo(PaymentStatus.COMPLETED, reason, timestamp);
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
            evaluateUpgrade(payment);
            auditLogPort.record(new AuditCommand(
                    null, null, "SYSTEM", "PAYMENT_CALLBACK_COMPLETED", "PAYMENT",
                    payment.getPaymentId(), payment.getTotalAmount(),
                    Map.of("state", previousState), Map.of("state", PaymentStatus.COMPLETED.name()), reason
            ));
            publishOutcome(payment, PaymentStatus.COMPLETED, reason, timestamp);
            log.info("Async callback resolved payment {} -> COMPLETED", payment.getPaymentReference());
        } else if (event.resolvedStatus() == PaymentStatus.FAILED) {
            String reason = event.reason() != null ? event.reason() : "Failed via async biller callback";
            payment.transitionTo(PaymentStatus.FAILED, reason, timestamp);
            walletOperationsPort.releaseHold(
                    payment.getHoldId(),
                    payment.getPaymentId(),
                    payment.getPaymentReference()
            );
            payment.transitionTo(PaymentStatus.REFUNDED, "Held funds released after async biller failure", timestamp);
            syncAndFlush(payment, entity);
            auditLogPort.record(new AuditCommand(
                    null, null, "SYSTEM", "PAYMENT_CALLBACK_REFUNDED", "PAYMENT",
                    payment.getPaymentId(), payment.getTotalAmount(),
                    Map.of("state", previousState), Map.of("state", PaymentStatus.REFUNDED.name()), reason
            ));
            publishOutcome(payment, PaymentStatus.FAILED, reason, timestamp);
            log.info("Async callback resolved payment {} -> REFUNDED", payment.getPaymentReference());
        }
    }

    private void syncAndFlush(Payment payment, PaymentEntity entity) {
        mapper.syncMutableFields(payment, entity);
        paymentRepository.saveAndFlush(entity);
        List<PaymentStateHistoryEntity> newRows = mapper.toNewHistoryEntities(payment);
        if (!newRows.isEmpty()) {
            historyRepository.saveAll(newRows);
        }
    }

    private void evaluateUpgrade(Payment payment) {
        if (payment.getCustomerId() == null) {
            return;
        }
        long completedCount = paymentRepository.countByCustomerIdAndState(payment.getCustomerId(), PaymentStatus.COMPLETED);
        long nonAppCount = paymentRepository.countByCustomerIdAndStateAndChannelNot(
                payment.getCustomerId(), PaymentStatus.COMPLETED, PaymentChannel.APP
        );
        compliancePort.evaluateUpgradeAfterCompletedPayment(payment.getCustomerId(), completedCount, nonAppCount == 0);
    }

    private void publishOutcome(Payment payment, PaymentStatus outcome, String reason, Instant at) {
        eventPublisher.publishEvent(new PaymentOutcomeEvent(
                payment.getPaymentId(), payment.getPaymentReference(), payment.getCustomerId(),
                outcome, payment.getTotalAmount(), reason, at
        ));
    }
}