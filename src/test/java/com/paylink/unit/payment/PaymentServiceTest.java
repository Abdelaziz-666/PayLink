package com.paylink.unit.payment;

import com.paylink.payment.application.PaymentService;
import com.paylink.payment.application.PaymentService.ExecutePaymentCommand;
import com.paylink.payment.application.PaymentService.PaymentExecutionResult;
import com.paylink.payment.domain.enums.InteractionOutcome;
import com.paylink.payment.domain.exception.IdempotencyConflictException;
import com.paylink.payment.domain.exception.PaymentRejectedException;
import com.paylink.payment.infrastructure.persistence.BillerInteractionEntity;
import com.paylink.payment.infrastructure.persistence.BillerInteractionJpaRepository;
import com.paylink.payment.infrastructure.persistence.PaymentEntity;
import com.paylink.payment.infrastructure.persistence.PaymentJpaRepository;
import com.paylink.payment.infrastructure.persistence.PaymentPersistenceMapper;
import com.paylink.payment.infrastructure.persistence.PaymentStateHistoryJpaRepository;
import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AccountCompliancePort;
import com.paylink.shared.ports.AccountCompliancePort.CustomerTierSnapshot;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.BillerGatewayPort;
import com.paylink.shared.ports.BillerGatewayPort.BillerDispatchResult;
import com.paylink.shared.ports.BillerGatewayPort.DispatchOutcome;
import com.paylink.shared.ports.FeeCalculatorPort;
import com.paylink.shared.ports.FeeCalculatorPort.FeeCalculationResult;
import com.paylink.shared.ports.FraudCheckPort;
import com.paylink.shared.ports.FraudCheckPort.FraudCheckResult;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PaymentServiceTest {

    private PaymentJpaRepository paymentRepository;
    private PaymentStateHistoryJpaRepository historyRepository;
    private BillerInteractionJpaRepository interactionRepository;
    private AccountCompliancePort compliancePort;
    private FraudCheckPort fraudCheckPort;
    private FeeCalculatorPort feeCalculatorPort;
    private WalletOperationsPort walletPort;
    private BillerGatewayPort billerGatewayPort;
    private AuditLogPort auditLogPort;
    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        paymentRepository = mock(PaymentJpaRepository.class);
        historyRepository = mock(PaymentStateHistoryJpaRepository.class);
        interactionRepository = mock(BillerInteractionJpaRepository.class);
        compliancePort = mock(AccountCompliancePort.class);
        fraudCheckPort = mock(FraudCheckPort.class);
        feeCalculatorPort = mock(FeeCalculatorPort.class);
        walletPort = mock(WalletOperationsPort.class);
        billerGatewayPort = mock(BillerGatewayPort.class);
        auditLogPort = mock(AuditLogPort.class);

        when(paymentRepository.save(any(PaymentEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.saveAndFlush(any(PaymentEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        paymentService = new PaymentService(
                paymentRepository,
                historyRepository,
                interactionRepository,
                new PaymentPersistenceMapper(),
                compliancePort,
                fraudCheckPort,
                feeCalculatorPort,
                walletPort,
                billerGatewayPort,
                auditLogPort
        );
    }

    @Test
    void shouldExecuteAppPaymentHoldFundsAndCaptureOnBillerSuccess() {
        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        UUID billerId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();

        stubValidCustomer(customerId, walletId);
        when(feeCalculatorPort.calculate(eq(billerId), eq(serviceId), eq(Money.ofEgp("350.00")), eq(false), any()))
                .thenReturn(new FeeCalculationResult(Money.ofEgp("2.50"), Money.zero(), null));
        when(fraudCheckPort.evaluate(any())).thenReturn(FraudCheckResult.pass());
        when(walletPort.placeHold(eq(walletId), eq(Money.ofEgp("352.50")), any(), eq("idem-app-1")))
                .thenReturn(holdId);
        when(billerGatewayPort.dispatchPayment(any()))
                .thenReturn(new BillerDispatchResult(DispatchOutcome.SUCCESS, "ELC-1001", "200", "Paid"));

        ExecutePaymentCommand cmd = new ExecutePaymentCommand(
                "idem-app-1",
                customerId,
                customerId,
                null,
                billerId,
                serviceId,
                "ELECTRICITY_POSTPAID",
                null,
                PaymentChannel.APP,
                false,
                "987654321",
                Map.of("meterNumber", "987654321"),
                Money.ofEgp("350.00")
        );

        PaymentExecutionResult result = paymentService.executePayment(cmd);

        assertFalse(result.replayed());
        assertEquals(PaymentStatus.COMPLETED, result.payment().getState());
        assertEquals("ELC-1001", result.payment().getBillerTxRef());
        assertEquals(Money.ofEgp("352.50"), result.payment().getTotalAmount());

        verify(walletPort).placeHold(eq(walletId), eq(Money.ofEgp("352.50")), any(), eq("idem-app-1"));
        verify(walletPort).captureHold(
                eq(holdId),
                eq(result.payment().getPaymentId()),
                eq(Money.ofEgp("350.00")),
                eq(Money.ofEgp("2.50")),
                eq(null),
                eq(Money.zero()),
                eq(result.payment().getPaymentReference())
        );
        verify(walletPort, never()).releaseHold(any(), any(), any());
    }

    @Test
    void shouldCreditAgentCommissionOnAgentAssistedPayment() {
        UUID agentId = UUID.randomUUID();
        UUID floatWalletId = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        UUID billerId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();

        when(compliancePort.isUserBlocked(agentId)).thenReturn(false);
        when(compliancePort.isAgentActive(agentId)).thenReturn(true);
        when(walletPort.getActiveAgentFloatWalletId(agentId)).thenReturn(floatWalletId);
        when(feeCalculatorPort.calculate(eq(billerId), eq(serviceId), eq(Money.ofEgp("200.00")), eq(true), any()))
                .thenReturn(new FeeCalculationResult(Money.ofEgp("5.00"), Money.ofEgp("2.00"), null));
        when(fraudCheckPort.evaluate(any())).thenReturn(FraudCheckResult.pass());
        when(walletPort.placeHold(eq(floatWalletId), eq(Money.ofEgp("205.00")), any(), eq("idem-agent-1")))
                .thenReturn(holdId);
        when(billerGatewayPort.dispatchPayment(any()))
                .thenReturn(new BillerDispatchResult(DispatchOutcome.SUCCESS, "AQUA-55", "200", "OK"));

        ExecutePaymentCommand cmd = new ExecutePaymentCommand(
                "idem-agent-1",
                null,
                agentId,
                agentId,
                billerId,
                serviceId,
                "WATER_BILL",
                null,
                PaymentChannel.AGENT_TERMINAL,
                true,
                "112233",
                Map.of("accountNumber", "112233"),
                Money.ofEgp("200.00")
        );

        PaymentExecutionResult result = paymentService.executePayment(cmd);

        assertEquals(PaymentStatus.COMPLETED, result.payment().getState());
        assertEquals(Money.ofEgp("2.00"), result.payment().getCommissionAmount());
        verify(walletPort).captureHold(
                eq(holdId),
                eq(result.payment().getPaymentId()),
                eq(Money.ofEgp("200.00")),
                eq(Money.ofEgp("5.00")),
                eq(agentId),
                eq(Money.ofEgp("2.00")),
                eq(result.payment().getPaymentReference())
        );
    }

    @Test
    void shouldReleaseHoldAndTransitionToRefundedWhenBillerRefuses() {
        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        UUID billerId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();

        stubValidCustomer(customerId, walletId);
        when(feeCalculatorPort.calculate(any(), any(), any(), anyBoolean(), any()))
                .thenReturn(new FeeCalculationResult(Money.ofEgp("2.50"), Money.zero(), null));
        when(fraudCheckPort.evaluate(any())).thenReturn(FraudCheckResult.pass());
        when(walletPort.placeHold(any(), any(), any(), any())).thenReturn(holdId);
        when(billerGatewayPort.dispatchPayment(any()))
                .thenReturn(new BillerDispatchResult(DispatchOutcome.FAILURE, null, "422", "Invalid meter number"));

        ExecutePaymentCommand cmd = new ExecutePaymentCommand(
                "idem-fail-1",
                customerId,
                customerId,
                null,
                billerId,
                serviceId,
                "ELECTRICITY",
                null,
                PaymentChannel.APP,
                false,
                "000000",
                Map.of("meterNumber", "000000"),
                Money.ofEgp("100.00")
        );

        PaymentExecutionResult result = paymentService.executePayment(cmd);

        assertEquals(PaymentStatus.REFUNDED, result.payment().getState());
        assertEquals("Invalid meter number", result.payment().getFailureReason());
        verify(walletPort).releaseHold(eq(holdId), eq(result.payment().getPaymentId()), any());
        verify(walletPort, never()).captureHold(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void shouldKeepFundsHeldAndScheduleRequeryWhenBillerTimesOut() {
        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();

        stubValidCustomer(customerId, walletId);
        when(feeCalculatorPort.calculate(any(), any(), any(), anyBoolean(), any()))
                .thenReturn(new FeeCalculationResult(Money.ofEgp("2.50"), Money.zero(), null));
        when(fraudCheckPort.evaluate(any())).thenReturn(FraudCheckResult.pass());
        when(walletPort.placeHold(any(), any(), any(), any())).thenReturn(holdId);
        when(billerGatewayPort.dispatchPayment(any()))
                .thenReturn(new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "504", "Gateway timeout"));

        ExecutePaymentCommand cmd = new ExecutePaymentCommand(
                "idem-timeout-1",
                customerId,
                customerId,
                null,
                UUID.randomUUID(),
                UUID.randomUUID(),
                "ELECTRICITY",
                null,
                PaymentChannel.APP,
                false,
                "12345",
                Map.of("meterNumber", "12345"),
                Money.ofEgp("150.00")
        );

        PaymentExecutionResult result = paymentService.executePayment(cmd);

        assertEquals(PaymentStatus.UNKNOWN, result.payment().getState());
        assertNotNull(result.payment().getNextRetryAt());
        verify(walletPort, never()).captureHold(any(), any(), any(), any(), any(), any(), any());
        verify(walletPort, never()).releaseHold(any(), any(), any());

        ArgumentCaptor<BillerInteractionEntity> interactionCaptor =
                ArgumentCaptor.forClass(BillerInteractionEntity.class);
        verify(interactionRepository).save(interactionCaptor.capture());
        assertEquals(InteractionOutcome.TIMEOUT, interactionCaptor.getValue().getOutcome());
    }

    @Test
    void shouldReplayExistingPaymentWhenIdempotencyKeyAndPayloadMatch() {
        UUID customerId = UUID.randomUUID();
        UUID billerId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();

        ExecutePaymentCommand cmd = new ExecutePaymentCommand(
                "idem-replay-1",
                customerId,
                customerId,
                null,
                billerId,
                serviceId,
                "ELECTRICITY",
                null,
                PaymentChannel.APP,
                false,
                "55555",
                Map.of("meterNumber", "55555"),
                Money.ofEgp("120.00")
        );

        String expectedHash = PaymentService.computeRequestHash(cmd);
        UUID existingPaymentId = UUID.randomUUID();
        Instant now = Instant.now();
        PaymentEntity existingEntity = new PaymentEntity(
                existingPaymentId,
                "PAY-EXISTING-01",
                "idem-replay-1",
                expectedHash,
                customerId,
                customerId,
                null,
                UUID.randomUUID(),
                UUID.randomUUID(),
                billerId,
                serviceId,
                null,
                null,
                PaymentChannel.APP,
                false,
                "55555",
                Map.of("meterNumber", "55555"),
                new BigDecimal("120.00"),
                new BigDecimal("2.50"),
                BigDecimal.ZERO,
                new BigDecimal("122.50"),
                PaymentStatus.COMPLETED,
                "ELC-OLD",
                null,
                0,
                null,
                null,
                now,
                now
        );

        when(paymentRepository.findByIdempotencyKey("idem-replay-1")).thenReturn(Optional.of(existingEntity));
        when(historyRepository.findByPaymentIdOrderByChangedAtAsc(existingPaymentId)).thenReturn(List.of());

        PaymentExecutionResult result = paymentService.executePayment(cmd);

        assertTrue(result.replayed());
        assertEquals(existingPaymentId, result.payment().getPaymentId());
        verifyNoInteractions(walletPort, billerGatewayPort);
    }

    @Test
    void shouldThrowConflictWhenIdempotencyKeyReusedWithDifferentPayload() {
        UUID customerId = UUID.randomUUID();
        UUID billerId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        Instant now = Instant.now();

        PaymentEntity existingEntity = new PaymentEntity(
                UUID.randomUUID(),
                "PAY-EXISTING-02",
                "idem-conflict-1",
                "different-original-hash",
                customerId,
                customerId,
                null,
                UUID.randomUUID(),
                UUID.randomUUID(),
                billerId,
                serviceId,
                null,
                null,
                PaymentChannel.APP,
                false,
                "55555",
                Map.of("meterNumber", "55555"),
                new BigDecimal("120.00"),
                new BigDecimal("2.50"),
                BigDecimal.ZERO,
                new BigDecimal("122.50"),
                PaymentStatus.COMPLETED,
                "ELC-OLD",
                null,
                0,
                null,
                null,
                now,
                now
        );

        when(paymentRepository.findByIdempotencyKey("idem-conflict-1")).thenReturn(Optional.of(existingEntity));

        ExecutePaymentCommand cmd = new ExecutePaymentCommand(
                "idem-conflict-1",
                customerId,
                customerId,
                null,
                billerId,
                serviceId,
                "ELECTRICITY",
                null,
                PaymentChannel.APP,
                false,
                "55555",
                Map.of("meterNumber", "55555"),
                Money.ofEgp("999.00")
        );

        assertThrows(IdempotencyConflictException.class, () -> paymentService.executePayment(cmd));
        verifyNoInteractions(walletPort, billerGatewayPort);
    }

    @Test
    void shouldRejectPaymentWhenFraudCheckFailsWithoutHoldingFunds() {
        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();

        stubValidCustomer(customerId, walletId);
        when(feeCalculatorPort.calculate(any(), any(), any(), anyBoolean(), any()))
                .thenReturn(new FeeCalculationResult(Money.ofEgp("2.50"), Money.zero(), null));
        when(fraudCheckPort.evaluate(any()))
                .thenReturn(FraudCheckResult.reject("Velocity threshold exceeded", true));

        ExecutePaymentCommand cmd = new ExecutePaymentCommand(
                "idem-fraud-1",
                customerId,
                customerId,
                null,
                UUID.randomUUID(),
                UUID.randomUUID(),
                "ELECTRICITY",
                null,
                PaymentChannel.APP,
                false,
                "12345",
                Map.of("meterNumber", "12345"),
                Money.ofEgp("100.00")
        );

        assertThrows(PaymentRejectedException.class, () -> paymentService.executePayment(cmd));
        verifyNoInteractions(walletPort, billerGatewayPort);
        assertNull(null);
    }

    private void stubValidCustomer(UUID customerId, UUID walletId) {
        when(compliancePort.isUserBlocked(customerId)).thenReturn(false);
        when(compliancePort.getCustomerTierSnapshot(customerId)).thenReturn(
                new CustomerTierSnapshot(
                        customerId,
                        VerificationLevel.BASIC,
                        Money.ofEgp("5.00"),
                        Money.ofEgp("10000.00"),
                        Money.ofEgp("5000.00"),
                        5,
                        60,
                        10,
                        "Africa/Cairo"
                )
        );
        when(paymentRepository.sumCustomerPrincipalSince(eq(customerId), any(), anyList()))
                .thenReturn(BigDecimal.ZERO);
        when(walletPort.getActiveCustomerWalletId(customerId)).thenReturn(walletId);
    }
}