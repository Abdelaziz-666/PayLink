package com.paylink.unit.payment;

import com.paylink.payment.application.command.PaymentCommandExecutor;
import com.paylink.payment.application.command.RequeryUnknownPaymentCommand;
import com.paylink.payment.application.scheduler.UnknownPaymentRequeryScheduler;
import com.paylink.payment.domain.enums.InteractionType;
import com.paylink.payment.infrastructure.persistence.BillerInteractionEntity;
import com.paylink.payment.infrastructure.persistence.BillerInteractionJpaRepository;
import com.paylink.payment.infrastructure.persistence.PaymentEntity;
import com.paylink.payment.infrastructure.persistence.PaymentJpaRepository;
import com.paylink.payment.infrastructure.persistence.PaymentPersistenceMapper;
import com.paylink.payment.infrastructure.persistence.PaymentStateHistoryJpaRepository;
import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.BillerGatewayPort;
import com.paylink.shared.ports.BillerGatewayPort.BillerDispatchResult;
import com.paylink.shared.ports.BillerGatewayPort.DispatchOutcome;
import com.paylink.shared.ports.WalletOperationsPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UnknownPaymentRequeryTest {

    private PaymentJpaRepository paymentRepository;
    private PaymentStateHistoryJpaRepository historyRepository;
    private BillerInteractionJpaRepository interactionRepository;
    private BillerGatewayPort billerGatewayPort;
    private WalletOperationsPort walletOperationsPort;
    private AuditLogPort auditLogPort;
    private PaymentCommandExecutor commandExecutor;
    private UnknownPaymentRequeryScheduler scheduler;

    @BeforeEach
    void setUp() {
        paymentRepository = mock(PaymentJpaRepository.class);
        historyRepository = mock(PaymentStateHistoryJpaRepository.class);
        interactionRepository = mock(BillerInteractionJpaRepository.class);
        billerGatewayPort = mock(BillerGatewayPort.class);
        walletOperationsPort = mock(WalletOperationsPort.class);
        auditLogPort = mock(AuditLogPort.class);
        commandExecutor = new PaymentCommandExecutor();

        when(paymentRepository.saveAndFlush(any(PaymentEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        scheduler = new UnknownPaymentRequeryScheduler(
                paymentRepository,
                historyRepository,
                interactionRepository,
                new PaymentPersistenceMapper(),
                billerGatewayPort,
                walletOperationsPort,
                auditLogPort,
                commandExecutor
        );
    }

    @Test
    void shouldCompletePaymentAndCaptureHoldWhenRequerySucceeds() {
        UUID paymentId = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        UUID billerId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-02T22:00:00Z");

        PaymentEntity unknownEntity = unknownPaymentEntity(paymentId, holdId, billerId, 0, now.minusSeconds(10));
        when(paymentRepository.findByStateAndNextRetryAtLessThanEqual(eq(PaymentStatus.UNKNOWN), any()))
                .thenReturn(List.of(unknownEntity));
        when(paymentRepository.findById(paymentId)).thenReturn(Optional.of(unknownEntity));
        when(historyRepository.findByPaymentIdOrderByChangedAtAsc(paymentId)).thenReturn(List.of());
        when(interactionRepository.countByPaymentId(paymentId)).thenReturn(1);
        when(billerGatewayPort.requeryPayment(billerId, "PAY-UNK-01", "EXT-INIT"))
                .thenReturn(new BillerDispatchResult(DispatchOutcome.SUCCESS, "EXT-CONFIRMED", "200", "Confirmed"));

        int processed = scheduler.processDueUnknownPayments();

        assertEquals(1, processed);
        assertEquals(PaymentStatus.COMPLETED, unknownEntity.getState());
        assertEquals("EXT-CONFIRMED", unknownEntity.getBillerTxRef());
        assertNull(unknownEntity.getNextRetryAt());

        verify(walletOperationsPort).captureHold(
                eq(holdId),
                eq(paymentId),
                eq(Money.ofEgp("200.00")),
                eq(Money.ofEgp("2.50")),
                eq(null),
                eq(Money.zero()),
                eq("PAY-UNK-01")
        );
        verify(walletOperationsPort, never()).releaseHold(any(), any(), any());

        ArgumentCaptor<BillerInteractionEntity> interactionCaptor =
                ArgumentCaptor.forClass(BillerInteractionEntity.class);
        verify(interactionRepository).save(interactionCaptor.capture());
        assertEquals(2, interactionCaptor.getValue().getAttemptNumber());
        assertEquals(InteractionType.UNKNOWN_REQUERY, interactionCaptor.getValue().getInteractionType());
    }

    @Test
    void shouldRefundAndReleaseHoldWhenRequeryConfirmsFailure() {
        UUID paymentId = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        UUID billerId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-02T22:00:00Z");

        PaymentEntity unknownEntity = unknownPaymentEntity(paymentId, holdId, billerId, 1, now.minusSeconds(10));
        when(paymentRepository.findByStateAndNextRetryAtLessThanEqual(eq(PaymentStatus.UNKNOWN), any()))
                .thenReturn(List.of(unknownEntity));
        when(paymentRepository.findById(paymentId)).thenReturn(Optional.of(unknownEntity));
        when(historyRepository.findByPaymentIdOrderByChangedAtAsc(paymentId)).thenReturn(List.of());
        when(interactionRepository.countByPaymentId(paymentId)).thenReturn(2);
        when(billerGatewayPort.requeryPayment(billerId, "PAY-UNK-01", "EXT-INIT"))
                .thenReturn(new BillerDispatchResult(DispatchOutcome.FAILURE, null, "422", "Account closed"));

        scheduler.processDueUnknownPayments();

        assertEquals(PaymentStatus.REFUNDED, unknownEntity.getState());
        assertEquals("Account closed", unknownEntity.getFailureReason());
        assertNull(unknownEntity.getNextRetryAt());

        verify(walletOperationsPort).releaseHold(holdId, paymentId, "PAY-UNK-01");
        verify(walletOperationsPort, never()).captureHold(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void shouldScheduleNextBackoffAttemptWhenRequeryTimesOutAgain() {
        UUID paymentId = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        UUID billerId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-02T22:00:00Z");

        PaymentEntity unknownEntity = unknownPaymentEntity(paymentId, holdId, billerId, 0, now.minusSeconds(5));
        when(paymentRepository.findByStateAndNextRetryAtLessThanEqual(eq(PaymentStatus.UNKNOWN), any()))
                .thenReturn(List.of(unknownEntity));
        when(paymentRepository.findById(paymentId)).thenReturn(Optional.of(unknownEntity));
        when(historyRepository.findByPaymentIdOrderByChangedAtAsc(paymentId)).thenReturn(List.of());
        when(interactionRepository.countByPaymentId(paymentId)).thenReturn(1);
        when(billerGatewayPort.requeryPayment(billerId, "PAY-UNK-01", "EXT-INIT"))
                .thenReturn(new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "504", "Still unreachable"));

        scheduler.processDueUnknownPayments();

        assertEquals(PaymentStatus.UNKNOWN, unknownEntity.getState());
        assertEquals(1, unknownEntity.getRetryCount());
        assertNotNull(unknownEntity.getNextRetryAt());
        verify(walletOperationsPort, never()).captureHold(any(), any(), any(), any(), any(), any(), any());
        verify(walletOperationsPort, never()).releaseHold(any(), any(), any());
    }

    @Test
    void shouldEscalateToManualReviewAfterThirdFailedRequeryAttemptWithoutReleasingHold() {
        UUID paymentId = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        UUID billerId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-02T22:00:00Z");

        PaymentEntity unknownEntity = unknownPaymentEntity(paymentId, holdId, billerId, 2, now.minusSeconds(5));
        when(paymentRepository.findByStateAndNextRetryAtLessThanEqual(eq(PaymentStatus.UNKNOWN), any()))
                .thenReturn(List.of(unknownEntity));
        when(paymentRepository.findById(paymentId)).thenReturn(Optional.of(unknownEntity));
        when(historyRepository.findByPaymentIdOrderByChangedAtAsc(paymentId)).thenReturn(List.of());
        when(interactionRepository.countByPaymentId(paymentId)).thenReturn(3);
        when(billerGatewayPort.requeryPayment(billerId, "PAY-UNK-01", "EXT-INIT"))
                .thenReturn(new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "504", "Timeout #3"));

        scheduler.processDueUnknownPayments();

        assertEquals(PaymentStatus.UNKNOWN, unknownEntity.getState());
        assertEquals(3, unknownEntity.getRetryCount());
        assertNull(unknownEntity.getNextRetryAt());
        verify(walletOperationsPort, never()).captureHold(any(), any(), any(), any(), any(), any(), any());
        verify(walletOperationsPort, never()).releaseHold(any(), any(), any());
        verify(auditLogPort, times(1)).record(any());
    }

    @Test
    void shouldRecordExecutedCommandsInCommandExecutorHistory() {
        PaymentCommandExecutor executor = new PaymentCommandExecutor();
        java.util.concurrent.atomic.AtomicBoolean ran = new java.util.concurrent.atomic.AtomicBoolean(false);
        com.paylink.payment.application.command.PaymentCommand cmd =
                new com.paylink.payment.application.command.PaymentCommand() {
                    @Override
                    public String commandName() {
                        return "TEST_CMD";
                    }

                    @Override
                    public void execute() {
                        ran.set(true);
                    }
                };

        executor.execute(cmd);

        org.junit.jupiter.api.Assertions.assertTrue(ran.get());
        assertEquals(1, executor.getExecutedCommandCount());
    }

    private PaymentEntity unknownPaymentEntity(
            UUID paymentId,
            UUID holdId,
            UUID billerId,
            int retryCount,
            Instant nextRetryAt
    ) {
        Instant now = Instant.parse("2026-12-02T21:55:00Z");
        return new PaymentEntity(
                paymentId,
                "PAY-UNK-01",
                "idem-unk-01",
                "hash-unk-01",
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                UUID.randomUUID(),
                holdId,
                billerId,
                UUID.randomUUID(),
                null,
                null,
                PaymentChannel.APP,
                false,
                "778899",
                Map.of("meterNumber", "778899"),
                new BigDecimal("200.00"),
                new BigDecimal("2.50"),
                BigDecimal.ZERO,
                new BigDecimal("202.50"),
                PaymentStatus.UNKNOWN,
                "EXT-INIT",
                "Biller timeout",
                retryCount,
                nextRetryAt,
                null,
                now,
                now
        );
    }
}