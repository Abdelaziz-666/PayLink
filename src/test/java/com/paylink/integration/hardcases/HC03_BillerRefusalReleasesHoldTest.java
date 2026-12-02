package com.paylink.integration.hardcases;

import com.paylink.account.application.AuthService;
import com.paylink.account.application.AuthService.RegisteredCustomerResult;
import com.paylink.shared.domain.vo.Money;
import com.paylink.wallet.application.TopUpService;
import com.paylink.wallet.application.WalletLedgerService;
import com.paylink.wallet.application.WalletLedgerService.WalletSummary;
import com.paylink.wallet.domain.enums.HoldStatus;
import com.paylink.wallet.infrastructure.persistence.HoldEntity;
import com.paylink.wallet.infrastructure.persistence.HoldJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class HC03_BillerRefusalReleasesHoldTest {

    @Autowired private AuthService authService;
    @Autowired private TopUpService topUpService;
    @Autowired private WalletLedgerService walletLedgerService;
    @Autowired private HoldJpaRepository holdRepository;

    @Test
    void billerRefusalReleasesHeldFundsAndRestoresAvailableBalance() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String phone = "010" + String.format("%08d", Math.floorMod(suffix.hashCode(), 100_000_000));
        RegisteredCustomerResult customer = authService.registerCustomer(
                "Sara", "Mahmoud", phone,
                "sara." + suffix + "@paylink.eg", "StrongPass#2026"
        );

        UUID walletId = customer.walletId();
        topUpService.topUpWallet(walletId, customer.userId(), "BANK_CARD", Money.ofEgp("500.00"), "TOPUP-HC03-" + suffix);

        String paymentRef = "PAY-HC03-" + suffix;
        UUID holdId = walletLedgerService.placeHold(walletId, Money.ofEgp("152.50"), paymentRef, "IDEMP-HC03-" + suffix);

        WalletSummary afterHold = walletLedgerService.getWalletSummary(walletId);
        assertThat(afterHold.totalBalanceEgp()).isEqualByComparingTo(new BigDecimal("500.00"));
        assertThat(afterHold.heldBalanceEgp()).isEqualByComparingTo(new BigDecimal("152.50"));
        assertThat(afterHold.availableBalanceEgp()).isEqualByComparingTo(new BigDecimal("347.50"));

        // Simulate biller refusal -> release hold
        walletLedgerService.releaseHold(holdId, null, paymentRef);

        HoldEntity releasedHold = holdRepository.findById(holdId).orElseThrow();
        assertThat(releasedHold.getStatus()).isEqualTo(HoldStatus.RELEASED);

        WalletSummary afterRelease = walletLedgerService.getWalletSummary(walletId);
        assertThat(afterRelease.totalBalanceEgp()).isEqualByComparingTo(new BigDecimal("500.00"));
        assertThat(afterRelease.heldBalanceEgp()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(afterRelease.availableBalanceEgp()).isEqualByComparingTo(new BigDecimal("500.00"));
        assertThat(walletLedgerService.verifyWalletMatchesLedger(walletId)).isTrue();
    }
}