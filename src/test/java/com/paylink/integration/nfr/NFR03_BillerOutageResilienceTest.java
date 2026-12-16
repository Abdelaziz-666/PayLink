package com.paylink.integration.nfr;

import com.paylink.account.application.AuthService;
import com.paylink.account.application.AuthService.RegisteredCustomerResult;
import com.paylink.payment.application.PaymentService;
import com.paylink.payment.application.PaymentService.ExecutePaymentCommand;
import com.paylink.payment.application.PaymentService.PaymentExecutionResult;
import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.BillerGatewayPort;
import com.paylink.shared.ports.BillerGatewayPort.BillerDispatchCommand;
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
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest
class NFR03_BillerOutageResilienceTest {

    private static final UUID ELECTROCO_BILLER_ID = UUID.fromString("11111111-1111-1111-1111-111111111101");
    private static final UUID ELECTROCO_SERVICE_ID = UUID.fromString("22222222-2222-2222-2222-222222222201");
    private static final UUID AQUACO_BILLER_ID = UUID.fromString("11111111-1111-1111-1111-111111111102");
    private static final UUID AQUACO_SERVICE_ID = UUID.fromString("22222222-2222-2222-2222-222222222202");
    private static final UUID TOPUPNET_BILLER_ID = UUID.fromString("11111111-1111-1111-1111-111111111103");
    private static final UUID TOPUPNET_SERVICE_ID = UUID.fromString("22222222-2222-2222-2222-222222222203");

    @Autowired private AuthService authService;
    @Autowired private TopUpService topUpService;
    @Autowired private WalletLedgerService walletLedgerService;
    @Autowired private PaymentService paymentService;

    @MockBean private BillerGatewayPort billerGatewayPort;

    @Test
    void aquaCoOutageDoesNotBlockElectroCoOrTopUpNetPayments() throws Exception {
        RegisteredCustomerResult aquaCustomer = registerAndFund("AquaUser");
        RegisteredCustomerResult electroCustomer = registerAndFund("ElectroUser");
        RegisteredCustomerResult topupCustomer = registerAndFund("TopUpUser");

        when(billerGatewayPort.dispatchPayment(any())).thenAnswer(invocation -> {
            BillerDispatchCommand cmd = invocation.getArgument(0);
            if (AQUACO_BILLER_ID.equals(cmd.billerId())) {
                Thread.sleep(600); // simulate AquaCo outage/timeout stall
                return new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "504", "AquaCo gateway timeout");
            }
            if (ELECTROCO_BILLER_ID.equals(cmd.billerId())) {
                return new BillerDispatchResult(DispatchOutcome.SUCCESS, "ELC-OK-" + UUID.randomUUID().toString().substring(0, 6), "200", "Paid");
            }
            if (TOPUPNET_BILLER_ID.equals(cmd.billerId())) {
                return new BillerDispatchResult(DispatchOutcome.ASYNC_ACCEPTED, "TOP-ACC-" + UUID.randomUUID().toString().substring(0, 6), "202", "Accepted");
            }
            throw new IllegalArgumentException("Unexpected biller: " + cmd.billerId());
        });

        ExecutorService pool = Executors.newFixedThreadPool(3);
        try {
            Callable<PaymentExecutionResult> aquaTask = () -> paymentService.executePayment(new ExecutePaymentCommand(
                    "IDEMP-NFR3-AQUA-" + UUID.randomUUID(),
                    aquaCustomer.userId(), aquaCustomer.userId(), null,
                    AQUACO_BILLER_ID, AQUACO_SERVICE_ID, "WATER_MONTHLY", null,
                    PaymentChannel.APP, false, "99887766", Map.of("subscription_id", "99887766"),
                    Money.ofEgp("100.00")
            ));

            Callable<PaymentExecutionResult> electroTask = () -> paymentService.executePayment(new ExecutePaymentCommand(
                    "IDEMP-NFR3-ELEC-" + UUID.randomUUID(),
                    electroCustomer.userId(), electroCustomer.userId(), null,
                    ELECTROCO_BILLER_ID, ELECTROCO_SERVICE_ID, "ELEC_POSTPAID", null,
                    PaymentChannel.APP, false, "55667788", Map.of("meter_number", "55667788"),
                    Money.ofEgp("100.00")
            ));

            Callable<PaymentExecutionResult> topupTask = () -> paymentService.executePayment(new ExecutePaymentCommand(
                    "IDEMP-NFR3-TOP-" + UUID.randomUUID(),
                    topupCustomer.userId(), topupCustomer.userId(), null,
                    TOPUPNET_BILLER_ID, TOPUPNET_SERVICE_ID, "MOBILE_RECHARGE", null,
                    PaymentChannel.APP, false, "01012345678", Map.of("mobile_number", "01012345678"),
                    Money.ofEgp("100.00")
            ));

            Future<PaymentExecutionResult> aquaFuture = pool.submit(aquaTask);
            Future<PaymentExecutionResult> electroFuture = pool.submit(electroTask);
            Future<PaymentExecutionResult> topupFuture = pool.submit(topupTask);

            PaymentExecutionResult electroRes = electroFuture.get();
            PaymentExecutionResult topupRes = topupFuture.get();
            PaymentExecutionResult aquaRes = aquaFuture.get();

            // Healthy billers complete normally despite AquaCo outage
            assertThat(electroRes.payment().getState()).isEqualTo(PaymentStatus.COMPLETED);
            assertThat(topupRes.payment().getState()).isEqualTo(PaymentStatus.SENT_TO_BILLER);

            // Outage biller transitions safely to UNKNOWN with funds kept held
            assertThat(aquaRes.payment().getState()).isEqualTo(PaymentStatus.UNKNOWN);

            WalletSummary aquaWallet = walletLedgerService.getWalletSummary(aquaCustomer.walletId());
            assertThat(aquaWallet.heldBalanceEgp()).isEqualByComparingTo(new BigDecimal("102.50"));
            assertThat(aquaWallet.availableBalanceEgp()).isEqualByComparingTo(new BigDecimal("397.50"));

            WalletSummary electroWallet = walletLedgerService.getWalletSummary(electroCustomer.walletId());
            assertThat(electroWallet.heldBalanceEgp()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(electroWallet.availableBalanceEgp()).isEqualByComparingTo(new BigDecimal("397.50"));

            WalletSummary topupWallet = walletLedgerService.getWalletSummary(topupCustomer.walletId());
            assertThat(topupWallet.heldBalanceEgp()).isEqualByComparingTo(new BigDecimal("101.50"));
            assertThat(topupWallet.availableBalanceEgp()).isEqualByComparingTo(new BigDecimal("398.50"));

            assertThat(walletLedgerService.verifyWalletMatchesLedger(aquaCustomer.walletId())).isTrue();
            assertThat(walletLedgerService.verifyWalletMatchesLedger(electroCustomer.walletId())).isTrue();
            assertThat(walletLedgerService.verifyWalletMatchesLedger(topupCustomer.walletId())).isTrue();
        } finally {
            pool.shutdownNow();
        }
    }

    private RegisteredCustomerResult registerAndFund(String name) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String phone = "012" + ThreadLocalRandom.current().nextInt(10_000_000, 99_999_999);
        RegisteredCustomerResult customer = authService.registerCustomer(
                name, "Test", phone, name.toLowerCase() + "." + suffix + "@paylink.eg", "StrongPass#2026"
        );
        topUpService.topUpWallet(
                customer.walletId(), customer.userId(), "BANK_CARD",
                Money.ofEgp("500.00"), "TOPUP-NFR3-" + suffix
        );
        return customer;
    }
}