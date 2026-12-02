package com.paylink.payment.application;

import com.paylink.audit.application.AuditLogService;
import com.paylink.audit.infrastructure.persistence.AuditLogEntity;
import com.paylink.payment.domain.exception.PaymentNotFoundException;
import com.paylink.payment.infrastructure.persistence.BillerInteractionEntity;
import com.paylink.payment.infrastructure.persistence.BillerInteractionJpaRepository;
import com.paylink.payment.infrastructure.persistence.PaymentEntity;
import com.paylink.payment.infrastructure.persistence.PaymentJpaRepository;
import com.paylink.payment.infrastructure.persistence.PaymentStateHistoryEntity;
import com.paylink.payment.infrastructure.persistence.PaymentStateHistoryJpaRepository;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.PaymentLookupPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class PaymentLookupService implements PaymentLookupPort {

    private final PaymentJpaRepository paymentRepository;
    private final PaymentStateHistoryJpaRepository historyRepository;
    private final BillerInteractionJpaRepository interactionRepository;
    private final AuditLogService auditLogService;

    public PaymentLookupService(
            PaymentJpaRepository paymentRepository,
            PaymentStateHistoryJpaRepository historyRepository,
            BillerInteractionJpaRepository interactionRepository,
            AuditLogService auditLogService
    ) {
        this.paymentRepository = paymentRepository;
        this.historyRepository = historyRepository;
        this.interactionRepository = interactionRepository;
        this.auditLogService = auditLogService;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PaymentSummary> findByReference(String paymentReference) {
        if (paymentReference == null || paymentReference.isBlank()) {
            return Optional.empty();
        }
        return paymentRepository.findByPaymentReference(paymentReference.trim())
                .map(entity -> new PaymentSummary(
                        entity.getPaymentId(),
                        entity.getPaymentReference(),
                        entity.getCustomerId(),
                        entity.getAgentId(),
                        entity.getState(),
                        Money.ofEgp(entity.getPrincipalAmountEgp()),
                        Money.ofEgp(entity.getCommissionAmountEgp())
                ));
    }

    @Transactional(readOnly = true)
    public PaymentFullHistoryView getPaymentFullHistory(String paymentReference) {
        if (paymentReference == null || paymentReference.isBlank()) {
            throw new IllegalArgumentException("Payment reference must not be blank");
        }
        String normalizedReference = paymentReference.trim();
        PaymentEntity payment = paymentRepository.findByPaymentReference(normalizedReference)
                .orElseThrow(() -> new PaymentNotFoundException(normalizedReference));

        List<PaymentStateHistoryEntity> stateHistory = historyRepository
                .findByPaymentIdOrderByChangedAtAsc(payment.getPaymentId());
        List<BillerInteractionEntity> billerInteractions = interactionRepository
                .findByPaymentIdOrderByAttemptNumberAsc(payment.getPaymentId());
        List<AuditLogEntity> auditLogs = auditLogService
                .findEntityHistory("PAYMENT", payment.getPaymentId());

        return new PaymentFullHistoryView(payment, stateHistory, billerInteractions, auditLogs);
    }

    public record PaymentFullHistoryView(
            PaymentEntity payment,
            List<PaymentStateHistoryEntity> stateHistory,
            List<BillerInteractionEntity> billerInteractions,
            List<AuditLogEntity> auditLogs
    ) {
    }
}