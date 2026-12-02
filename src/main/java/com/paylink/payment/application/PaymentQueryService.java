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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PaymentQueryService {

    private final PaymentJpaRepository paymentRepository;
    private final PaymentStateHistoryJpaRepository historyRepository;
    private final BillerInteractionJpaRepository interactionRepository;
    private final AuditLogService auditLogService;

    public PaymentQueryService(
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