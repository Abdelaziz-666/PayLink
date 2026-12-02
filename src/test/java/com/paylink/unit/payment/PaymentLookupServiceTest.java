package com.paylink.unit.payment;

import com.paylink.audit.application.AuditLogService;
import com.paylink.audit.infrastructure.persistence.AuditLogEntity;
import com.paylink.audit.infrastructure.persistence.AuditLogJpaRepository;
import com.paylink.payment.application.PaymentLookupService;
import com.paylink.payment.application.PaymentQueryService;
import com.paylink.payment.application.PaymentQueryService.PaymentFullHistoryView;
import com.paylink.payment.domain.enums.InteractionOutcome;
import com.paylink.payment.domain.enums.InteractionType;
import com.paylink.payment.domain.exception.PaymentNotFoundException;
import com.paylink.payment.infrastructure.persistence.BillerInteractionEntity;
import com.paylink.payment.infrastructure.persistence.BillerInteractionJpaRepository;
import com.paylink.payment.infrastructure.persistence.PaymentEntity;
import com.paylink.payment.infrastructure.persistence.PaymentJpaRepository;
import com.paylink.payment.infrastructure.persistence.PaymentStateHistoryEntity;
import com.paylink.payment.infrastructure.persistence.PaymentStateHistoryJpaRepository;
import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.PaymentLookupPort.PaymentSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PaymentLookupServiceTest {

    private PaymentJpaRepository paymentRepository;
    private PaymentStateHistoryJpaRepository historyRepository;
    private BillerInteractionJpaRepository interactionRepository;
    private AuditLogJpaRepository auditLogRepository;
    private PaymentLookupService lookupService;
    private PaymentQueryService queryService;

    @BeforeEach
    void setUp() {
        paymentRepository = mock(PaymentJpaRepository.class);
        historyRepository = mock(PaymentStateHistoryJpaRepository.class);
        interactionRepository = mock(BillerInteractionJpaRepository.class);
        auditLogRepository = mock(AuditLogJpaRepository.class);
        AuditLogService auditLogService = new AuditLogService(auditLogRepository);
        lookupService = new PaymentLookupService(paymentRepository);
        queryService = new PaymentQueryService(
                paymentRepository,
                historyRepository,
                interactionRepository,
                auditLogService
        );
    }

    @Test
    void shouldReturnPaymentSummaryWhenReferenceExists() {
        UUID paymentId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID agentId = UUID.randomUUID();

        PaymentEntity entity = sampleEntity(paymentId, "PAY-2026-1001", customerId, agentId, PaymentStatus.COMPLETED);
        when(paymentRepository.findByPaymentReference("PAY-2026-1001")).thenReturn(Optional.of(entity));

        Optional<PaymentSummary> result = lookupService.findByReference("PAY-2026-1001");

        assertTrue(result.isPresent());
        PaymentSummary summary = result.get();
        assertEquals(paymentId, summary.paymentId());
        assertEquals("PAY-2026-1001", summary.paymentReference());
        assertEquals(customerId, summary.customerId());
        assertEquals(agentId, summary.agentId());
        assertEquals(PaymentStatus.COMPLETED, summary.status());
        assertEquals(Money.ofEgp("350.00"), summary.principalAmount());
        assertEquals(Money.ofEgp("1.00"), summary.commissionAmount());
    }

    @Test
    void shouldReturnEmptySummaryWhenReferenceDoesNotExist() {
        when(paymentRepository.findByPaymentReference("PAY-MISSING")).thenReturn(Optional.empty());

        Optional<PaymentSummary> result = lookupService.findByReference("PAY-MISSING");

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldReturnFullChronologicalHistoryForSupportInspection() {
        UUID paymentId = UUID.randomUUID();
        PaymentEntity entity = sampleEntity(paymentId, "PAY-2026-2002", UUID.randomUUID(), null, PaymentStatus.COMPLETED);
        Instant t0 = Instant.parse("2026-12-02T12:00:00Z");

        PaymentStateHistoryEntity h1 = new PaymentStateHistoryEntity(
                paymentId, null, PaymentStatus.INITIATED, "Payment initiated", t0
        );
        PaymentStateHistoryEntity h2 = new PaymentStateHistoryEntity(
                paymentId, PaymentStatus.INITIATED, PaymentStatus.FUNDS_HELD, "Funds held", t0.plusSeconds(1)
        );
        BillerInteractionEntity interaction = new BillerInteractionEntity(
                paymentId,
                1,
                InteractionType.INITIAL_DISPATCH,
                "REQ-2002-1",
                "200",
                "Paid",
                "ELC-9988",
                InteractionOutcome.SUCCESS,
                t0.plusSeconds(2),
                t0.plusSeconds(3)
        );
        AuditLogEntity audit = new AuditLogEntity(
                entity.getInitiatedByUserId(),
                UUID.randomUUID(),
                "USER",
                "PAYMENT_DEBIT",
                "PAYMENT",
                paymentId,
                new BigDecimal("352.50"),
                Map.of("state", "SENT_TO_BILLER"),
                Map.of("state", "COMPLETED"),
                "Payment settled",
                t0.plusSeconds(3)
        );

        when(paymentRepository.findByPaymentReference("PAY-2026-2002")).thenReturn(Optional.of(entity));
        when(historyRepository.findByPaymentIdOrderByChangedAtAsc(paymentId)).thenReturn(List.of(h1, h2));
        when(interactionRepository.findByPaymentIdOrderByAttemptNumberAsc(paymentId))
                .thenReturn(List.of(interaction));
        when(auditLogRepository.findByEntityTypeAndEntityIdOrderByCreatedAtAsc("PAYMENT", paymentId))
                .thenReturn(List.of(audit));

        PaymentFullHistoryView view = queryService.getPaymentFullHistory("PAY-2026-2002");

        assertEquals("PAY-2026-2002", view.payment().getPaymentReference());
        assertEquals(2, view.stateHistory().size());
        assertEquals(1, view.billerInteractions().size());
        assertEquals(1, view.auditLogs().size());
    }

    @Test
    void shouldRejectBlankReferenceWithoutQueryingDatabase() {
        assertThrows(IllegalArgumentException.class, () -> queryService.getPaymentFullHistory("   "));
        verifyNoInteractions(paymentRepository, historyRepository, interactionRepository, auditLogRepository);
    }

    @Test
    void shouldThrowNotFoundWhenSupportSearchesUnknownReference() {
        when(paymentRepository.findByPaymentReference("PAY-UNKNOWN")).thenReturn(Optional.empty());

        assertThrows(PaymentNotFoundException.class, () -> queryService.getPaymentFullHistory("PAY-UNKNOWN"));
    }

    private PaymentEntity sampleEntity(
            UUID paymentId,
            String reference,
            UUID customerId,
            UUID agentId,
            PaymentStatus status
    ) {
        Instant now = Instant.parse("2026-12-02T12:00:00Z");
        return new PaymentEntity(
                paymentId,
                reference,
                "idem-" + reference,
                "hash-" + reference,
                customerId,
                UUID.randomUUID(),
                agentId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                null,
                agentId != null ? PaymentChannel.AGENT_TERMINAL : PaymentChannel.APP,
                false,
                "12345678",
                Map.of("meterNumber", "12345678"),
                new BigDecimal("350.00"),
                new BigDecimal("2.50"),
                agentId != null ? new BigDecimal("1.00") : BigDecimal.ZERO,
                new BigDecimal("352.50"),
                status,
                "ELC-9988",
                null,
                0,
                null,
                null,
                now,
                now
        );
    }
}