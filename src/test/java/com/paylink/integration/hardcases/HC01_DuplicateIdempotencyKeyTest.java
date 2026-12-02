package com.paylink.integration.hardcases;

import com.paylink.account.application.AuthService;
import com.paylink.account.application.AuthService.RegisteredCustomerResult;
import com.paylink.payment.application.PaymentService;
import com.paylink.payment.application.PaymentService.ExecutePaymentCommand;
import com.paylink.payment.application.PaymentService.PaymentExecutionResult;
import com.paylink.payment.domain.exception.IdempotencyConflictException;
import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.BillerGatewayPort;
import com.paylink.shared.ports.BillerGatewayPort.BillerDispatchResult;
import com.paylink.shared.ports.BillerGatewayPort.DispatchOutcome;
import com.paylink.wallet.application.TopUpService;
import com.paylink.wallet.application.WalletLedgerService;
import com.paylink.wallet.application.WalletLedgerService.WalletSummary;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
class HC01_DuplicateIdempotencyKeyTest {

    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;
    @Autowired private AuthService authService;
    @Autowired private TopUpService topUpService;
    @Autowired private WalletLedgerService walletLedgerService;
    @Autowired private PaymentService paymentService;

    @MockBean private BillerGatewayPort billerGatewayPort;

    @Test
    void duplicateIdempotencyKeyPreventsDoubleDebitAndRejectsPayloadMutation() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String phone = "011" + String.format("%08d", Math.floorMod(suffix.hashCode(), 100_000_000));
        RegisteredCustomerResult customer = authService.registerCustomer(
                "Nour", "Hassan", phone,
                "nour." + suffix + "@paylink.eg", "StrongPass#2026"
        );

        UUID walletId = customer.walletId();
        topUpService.topUpWallet(
                walletId,
                customer.userId(),
                "BANK_CARD",
                Money.ofEgp("500.00"),
                "TOPUP-HC01-" + suffix
        );

        when(billerGatewayPort.dispatchPayment(any()))
                .thenReturn(new BillerDispatchResult(DispatchOutcome.SUCCESS, "ELC-HC01-" + suffix, "200", "Paid"));

        Map<String, Object> seededService = jdbcTemplate.queryForMap(
                "SELECT biller_id, service_id, service_code FROM services LIMIT 1"
        );
        UUID billerId = (UUID) seededService.get("biller_id");
        UUID serviceId = (UUID) seededService.get("service_id");
        String serviceCode = (String) seededService.get("service_code");
        String idempotencyKey = "IDEMP-HC01-" + suffix;

        ExecutePaymentCommand originalCommand = new ExecutePaymentCommand(
                idempotencyKey,
                customer.userId(),
                customer.userId(),
                null,
                billerId,
                serviceId,
                "ELECTRICITY_POSTPAID",
                null,
                PaymentChannel.APP,
                false,
                "44556677",
                Map.of("meterNumber", "44556677"),
                Money.ofEgp("150.00")
        );

        PaymentExecutionResult first = paymentService.executePayment(originalCommand);
        PaymentExecutionResult replay = paymentService.executePayment(originalCommand);

        assertThat(first.replayed()).isFalse();
        assertThat(replay.replayed()).isTrue();
        assertThat(replay.payment().getPaymentId()).isEqualTo(first.payment().getPaymentId());
        assertThat(replay.payment().getPaymentReference()).isEqualTo(first.payment().getPaymentReference());
        assertThat(replay.payment().getState()).isEqualTo(PaymentStatus.COMPLETED);

        verify(billerGatewayPort, times(1)).dispatchPayment(any());

        WalletSummary summary = walletLedgerService.getWalletSummary(walletId);
        assertThat(summary.totalBalanceEgp()).isEqualByComparingTo(new BigDecimal("347.50"));
        assertThat(summary.heldBalanceEgp()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(summary.availableBalanceEgp()).isEqualByComparingTo(new BigDecimal("347.50"));

        ExecutePaymentCommand conflictingCommand = new ExecutePaymentCommand(
                idempotencyKey,
                customer.userId(),
                customer.userId(),
                null,
                billerId,
                serviceId,
                "ELECTRICITY_POSTPAID",
                null,
                PaymentChannel.APP,
                false,
                "44556677",
                Map.of("meterNumber", "44556677"),
                Money.ofEgp("250.00")
        );

        assertThrows(IdempotencyConflictException.class, () -> paymentService.executePayment(conflictingCommand));
    }
}