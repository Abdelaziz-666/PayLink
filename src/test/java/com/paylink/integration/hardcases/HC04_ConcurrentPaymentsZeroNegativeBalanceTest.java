package com.paylink.integration.hardcases;

import com.paylink.account.application.AuthService;
import com.paylink.account.application.AuthService.RegisteredCustomerResult;
import com.paylink.shared.domain.vo.Money;
import com.paylink.wallet.application.TopUpService;
import com.paylink.wallet.application.WalletLedgerService;
import com.paylink.wallet.application.WalletLedgerService.WalletSummary;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class HC04_ConcurrentPaymentsZeroNegativeBalanceTest {

    @Autowired private AuthService authService;
    @Autowired private TopUpService topUpService;
    @Autowired private WalletLedgerService walletLedgerService;

    @Test
    void concurrentHoldsNeverOverdrawWalletOrProduceNegativeAvailableBalance() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String phone = "011" + String.format("%08d", Math.floorMod(suffix.hashCode(), 100_000_000));
        RegisteredCustomerResult customer = authService.registerCustomer(
                "Omar", "Hassan", phone,
                "omar." + suffix + "@paylink.eg", "StrongPass#2026"
        );

        UUID walletId = customer.walletId();
        // Wallet has 300.00 EGP; 10 concurrent threads each attempt to hold 100.00 EGP -> max 3 can succeed
        topUpService.topUpWallet(walletId, customer.userId(), "BANK_TRANSFER", Money.ofEgp("300.00"), "TOPUP-HC04-" + suffix);

        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger rejectedCount = new AtomicInteger(0);

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                startGate.await();
                try {
                    walletLedgerService.placeHold(
                            walletId,
                            Money.ofEgp("100.00"),
                            "PAY-HC04-" + suffix + "-" + idx,
                            "IDEMP-HC04-" + suffix + "-" + idx
                    );
                    successCount.incrementAndGet();
                } catch (IllegalStateException ex) {
                    rejectedCount.incrementAndGet();
                }
                return null;
            }));
        }

        startGate.countDown();
        for (Future<?> f : futures) {
            f.get(15, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(successCount.get()).isEqualTo(3);
        assertThat(rejectedCount.get()).isEqualTo(7);

        WalletSummary finalSummary = walletLedgerService.getWalletSummary(walletId);
        assertThat(finalSummary.totalBalanceEgp()).isEqualByComparingTo(new BigDecimal("300.00"));
        assertThat(finalSummary.heldBalanceEgp()).isEqualByComparingTo(new BigDecimal("300.00"));
        assertThat(finalSummary.availableBalanceEgp()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(finalSummary.availableBalanceEgp()).isGreaterThanOrEqualTo(BigDecimal.ZERO);
        assertThat(walletLedgerService.verifyWalletMatchesLedger(walletId)).isTrue();
    }
}