package com.paylink.integration.hardcases;

import com.paylink.account.application.AuthService;
import com.paylink.account.application.AuthService.RegisteredCustomerResult;
import com.paylink.notification.application.NotificationService;
import com.paylink.notification.domain.enums.NotificationChannel;
import com.paylink.notification.domain.enums.NotificationStatus;
import com.paylink.notification.infrastructure.persistence.NotificationEntity;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = "paylink.notifications.sms.simulate-failure=true")
class HC05_SmsOutageDoesNotBlockPaymentTest {

    private static final UUID ELECTROCO_BILLER_ID = UUID.fromString("11111111-1111-1111-1111-111111111101");
    private static final UUID ELECTROCO_SERVICE_ID = UUID.fromString("22222222-2222-2222-2222-222222222201");

    @Autowired private AuthService authService;
    @Autowired private TopUpService topUpService;
    @Autowired private WalletLedgerService walletLedgerService;
    @Autowired private PaymentService paymentService;
    @Autowired private PaymentJpaRepository paymentRepository;
    @Autowired private NotificationService notificationService;

    @MockBean private BillerGatewayPort billerGatewayPort;

    @Test
    void smsOutageDoesNotPreventPaymentCompletionAndRetriesSmsUntilUndelivered() throws InterruptedException {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String phone = "010" + ThreadLocalRandom.current().nextInt(10_000_000, 99_999_999);
        RegisteredCustomerResult customer = authService.registerCustomer(
                "Mona", "Tarek", phone,
                "mona." + suffix + "@paylink.eg", "StrongPass#2026"
        );

        UUID walletId = customer.walletId();
        topUpService.topUpWallet(
                walletId, customer.userId(), "BANK_CARD",
                Money.ofEgp("500.00"), "TOPUP-HC05-" + suffix
        );

        when(billerGatewayPort.dispatchPayment(any()))
                .thenReturn(new BillerDispatchResult(DispatchOutcome.SUCCESS, "ELC-HC05-" + suffix, "200", "Paid"));

        ExecutePaymentCommand cmd = new ExecutePaymentCommand(
                "IDEMP-HC05-" + suffix,
                customer.userId(),
                customer.userId(),
                null,
                ELECTROCO_BILLER_ID,
                ELECTROCO_SERVICE_ID,
                "ELEC_POSTPAID",
                null,
                PaymentChannel.APP,
                false,
                "12345678",
                Map.of("meter_number", "12345678"),
                Money.ofEgp("150.00")
        );

        PaymentExecutionResult result = paymentService.executePayment(cmd);
        UUID paymentId = result.payment().getPaymentId();

        // 1. Payment still completes immediately despite SMS provider outage
        assertThat(result.payment().getState()).isEqualTo(PaymentStatus.COMPLETED);

        // 2. Wait briefly for the @Async AFTER_COMMIT notification listener to persist & run attempt 1
        List<NotificationEntity> notifications = List.of();
        long deadline = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline) {
            notifications = notificationService.findByPayment(paymentId);
            boolean smsAttempted = notifications.stream()
                    .anyMatch(n -> n.getChannel() == NotificationChannel.SMS && n.getAttemptCount() >= 1);
            boolean pushAttempted = notifications.stream()
                    .anyMatch(n -> n.getChannel() == NotificationChannel.PUSH && n.getAttemptCount() >= 1);
            if (smsAttempted && pushAttempted) {
                break;
            }
            Thread.sleep(100);
        }

        NotificationEntity sms = notifications.stream()
                .filter(n -> n.getChannel() == NotificationChannel.SMS)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Expected SMS notification to be created"));

        NotificationEntity push = notifications.stream()
                .filter(n -> n.getChannel() == NotificationChannel.PUSH)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Expected PUSH notification to be created"));

        assertThat(push.getDeliveryStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(sms.getDeliveryStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(sms.getAttemptCount()).isEqualTo(1);
        assertThat(sms.getFailureReason()).containsIgnoringCase("SMS provider is unavailable");

        // 3. Execute the 3 configured retries while SMS provider remains down -> UNDELIVERED
        UUID smsId = sms.getNotificationId();
        assertThat(notificationService.attemptDelivery(smsId)).isFalse(); // retry 1 (attempt 2)
        assertThat(notificationService.attemptDelivery(smsId)).isFalse(); // retry 2 (attempt 3)
        assertThat(notificationService.attemptDelivery(smsId)).isFalse(); // retry 3 (attempt 4)

        NotificationEntity finalSms = notificationService.findByPayment(paymentId).stream()
                .filter(n -> n.getNotificationId().equals(smsId))
                .findFirst()
                .orElseThrow();

        assertThat(finalSms.getAttemptCount()).isEqualTo(4);
        assertThat(finalSms.getDeliveryStatus()).isEqualTo(NotificationStatus.UNDELIVERED);
        assertThat(finalSms.isInRecoveryQueue()).isTrue();

        // 4. Verify payment status and wallet ledger remain completely unaffected
        PaymentEntity persistedPayment = paymentRepository.findById(paymentId).orElseThrow();
        assertThat(persistedPayment.getState()).isEqualTo(PaymentStatus.COMPLETED);

        WalletSummary summary = walletLedgerService.getWalletSummary(walletId);
        assertThat(summary.totalBalanceEgp()).isEqualByComparingTo(new BigDecimal("347.50"));
        assertThat(summary.heldBalanceEgp()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(summary.availableBalanceEgp()).isEqualByComparingTo(new BigDecimal("347.50"));
        assertThat(walletLedgerService.verifyWalletMatchesLedger(walletId)).isTrue();
    }
}