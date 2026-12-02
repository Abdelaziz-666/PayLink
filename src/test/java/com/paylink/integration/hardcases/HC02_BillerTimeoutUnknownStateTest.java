package com.paylink.integration.hardcases;

import com.paylink.account.application.AuthService;
import com.paylink.account.application.AuthService.RegisteredCustomerResult;
import com.paylink.payment.application.PaymentService;
import com.paylink.payment.application.PaymentService.ExecutePaymentCommand;
import com.paylink.payment.application.PaymentService.PaymentExecutionResult;
import com.paylink.payment.infrastructure.persistence.PaymentEntity;
import com.paylink.payment.infrastructure.persistence.PaymentJpaRepository;
import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.BillerGatewayPort;
import com.paylink.shared.ports.BillerGatewayPort.BillerDispatchResult;
import com.paylink.shared.ports.BillerGatewayPort.DispatchOutcome;
import com.paylink.wallet.application.TopUpService;
import com.paylink.wallet.application.WalletLedgerService;
import com.paylink.wallet.application.WalletLedgerService.WalletSummary;
import com.paylink.wallet.domain.enums.HoldStatus;
import com.paylink.wallet.infrastructure.persistence.HoldEntity;
import com.paylink.wallet.infrastructure.persistence.HoldJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest
class HC02_BillerTimeoutUnknownStateTest {

    @Autowired private AuthService authService;
    @Autowired private TopUpService topUpService;
    @Autowired private WalletLedgerService walletLedgerService;
    @Autowired private PaymentService paymentService;
    @Autowired private PaymentJpaRepository paymentRepository;
    @Autowired private HoldJpaRepository holdRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    @MockBean private BillerGatewayPort billerGatewayPort;

    @Test
    void billerTimeoutTransitionsPaymentToUnknownAndKeepsFundsHeld() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String phone = "012" + String.format("%08d", Math.floorMod(suffix.hashCode(), 100_000_000));
        RegisteredCustomerResult customer = authService.registerCustomer(
                "Omar", "Tarek", phone,
                "omar." + suffix + "@paylink.eg", "StrongPass#2026"
        );

        UUID walletId = customer.walletId();
        topUpService.topUpWallet(
                walletId,
                customer.userId(),
                "BANK_CARD",
                Money.ofEgp("500.00"),
                "TOPUP-HC02-" + suffix
        );

        when(billerGatewayPort.dispatchPayment(any()))
                .thenReturn(new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "504", "Biller read timeout"));

        Map<String, Object> seededService = jdbcTemplate.queryForMap(
                "SELECT biller_id, service_id, service_code FROM services LIMIT 1"
        );
        UUID billerId = (UUID) seededService.get("biller_id");
        UUID serviceId = (UUID) seededService.get("service_id");
        String serviceCode = (String) seededService.get("service_code");

        ExecutePaymentCommand cmd = new ExecutePaymentCommand(
                "IDEMP-HC02-" + suffix,
                customer.userId(),
                customer.userId(),
                null,
                billerId,
                serviceId,
                serviceCode,
                null,
                PaymentChannel.APP,
                false,
                "99887766",
                Map.of("accountNumber", "99887766"),
                Money.ofEgp("150.00")
        );

        PaymentExecutionResult result = paymentService.executePayment(cmd);

        assertThat(result.payment().getState()).isEqualTo(PaymentStatus.UNKNOWN);
        assertThat(result.payment().getNextRetryAt()).isNotNull();

        PaymentEntity persisted = paymentRepository.findById(result.payment().getPaymentId()).orElseThrow();
        assertThat(persisted.getState()).isEqualTo(PaymentStatus.UNKNOWN);
        assertThat(persisted.getHoldId()).isNotNull();

        HoldEntity hold = holdRepository.findById(persisted.getHoldId()).orElseThrow();
        assertThat(hold.getStatus()).isNotEqualTo(HoldStatus.RELEASED);

        WalletSummary walletSummary = walletLedgerService.getWalletSummary(walletId);
        assertThat(walletSummary.totalBalanceEgp()).isEqualByComparingTo(new BigDecimal("500.00"));
        assertThat(walletSummary.heldBalanceEgp()).isEqualByComparingTo(new BigDecimal("152.50"));
        assertThat(walletSummary.availableBalanceEgp()).isEqualByComparingTo(new BigDecimal("347.50"));
    }
}