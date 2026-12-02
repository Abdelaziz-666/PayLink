package com.paylink.unit.wallet;

import com.paylink.shared.domain.enums.SharedEnums.LedgerEntryType;
import com.paylink.shared.domain.enums.SharedEnums.WalletType;
import com.paylink.shared.domain.vo.Money;
import com.paylink.wallet.domain.enums.HoldStatus;
import com.paylink.wallet.domain.enums.WalletStatus;
import com.paylink.wallet.domain.model.Hold;
import com.paylink.wallet.domain.model.LedgerEntry;
import com.paylink.wallet.domain.model.Wallet;
import com.paylink.wallet.domain.service.LedgerBalanceCalculator;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class WalletLedgerDomainTest {

    private final LedgerBalanceCalculator calculator = new LedgerBalanceCalculator();

    @Test
    void shouldCreditWalletAndComputeAvailableBalanceFromLedger() {
        UUID walletId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Wallet wallet = Wallet.createNew(walletId, userId, WalletType.CUSTOMER);

        LedgerEntry topUpEntry = wallet.credit(
                Money.ofEgp("200.00"),
                LedgerEntryType.TOPUP_CARD,
                "TOPUP-001",
                "idem-topup-1",
                "Card top-up",
                null,
                UUID.randomUUID(),
                null,
                Instant.now());

        assertEquals(Money.ofEgp("200.00"), wallet.getTotalBalance());
        assertEquals(Money.zero(), wallet.getHeldBalance());
        assertEquals(Money.ofEgp("200.00"), wallet.getAvailableBalance());
        assertEquals(Money.ofEgp("200.00"), calculator.computeTotalBalance(List.of(topUpEntry)));
        assertEquals(Money.ofEgp("200.00"), calculator.computeAvailableBalance(List.of(topUpEntry)));
    }

    @Test
    void shouldPlaceHoldAndPreventNegativeAvailableBalance() {
        Wallet wallet = Wallet.createNew(UUID.randomUUID(), UUID.randomUUID(), WalletType.CUSTOMER);
        LedgerEntry credit = wallet.credit(
                Money.ofEgp("100.00"),
                LedgerEntryType.TOPUP_AGENT_CASH,
                "TOPUP-002",
                "idem-topup-2",
                "Agent cash top-up",
                null,
                UUID.randomUUID(),
                null,
                Instant.now());

        Wallet.HoldPlacement placement = wallet.placeHold(
                Money.ofEgp("60.00"),
                "PAY-001",
                "idem-hold-1",
                Instant.now());

        Hold hold = placement.hold();
        LedgerEntry holdEntry = placement.ledgerEntry();

        assertEquals(HoldStatus.ACTIVE, hold.getStatus());
        assertEquals(Money.ofEgp("100.00"), wallet.getTotalBalance());
        assertEquals(Money.ofEgp("60.00"), wallet.getHeldBalance());
        assertEquals(Money.ofEgp("40.00"), wallet.getAvailableBalance());

        assertThrows(IllegalStateException.class,
                () -> wallet.placeHold(Money.ofEgp("60.00"), "PAY-002", "idem-hold-2", Instant.now()));

        List<LedgerEntry> entries = List.of(credit, holdEntry);
        assertEquals(Money.ofEgp("100.00"), calculator.computeTotalBalance(entries));
        assertEquals(Money.ofEgp("60.00"), calculator.computeHeldBalance(entries));
        assertEquals(Money.ofEgp("40.00"), calculator.computeAvailableBalance(entries));
        assertTrue(calculator.matchesWallet(wallet, entries));
    }

    @Test
    void shouldCaptureHoldAndSettleTotalAndHeldBalances() {
        Wallet wallet = Wallet.createNew(UUID.randomUUID(), UUID.randomUUID(), WalletType.CUSTOMER);
        LedgerEntry credit = wallet.credit(
                Money.ofEgp("100.00"), LedgerEntryType.TOPUP_CARD, "TOPUP-003", null,
                "Top-up", null, UUID.randomUUID(), null, Instant.now());
        Wallet.HoldPlacement placement = wallet.placeHold(
                Money.ofEgp("62.50"), "PAY-003", "idem-hold-3", Instant.now());

        LedgerEntry debit = wallet.captureHold(placement.hold(), UUID.randomUUID(), "PAY-003", Instant.now());

        assertEquals(HoldStatus.CAPTURED, placement.hold().getStatus());
        assertEquals(Money.ofEgp("37.50"), wallet.getTotalBalance());
        assertEquals(Money.zero(), wallet.getHeldBalance());
        assertEquals(Money.ofEgp("37.50"), wallet.getAvailableBalance());

        List<LedgerEntry> entries = List.of(credit, placement.ledgerEntry(), debit);
        assertTrue(calculator.matchesWallet(wallet, entries));
    }

    @Test
    void shouldReleaseHoldBackToAvailableBalanceOnFailure() {
        Wallet wallet = Wallet.createNew(UUID.randomUUID(), UUID.randomUUID(), WalletType.CUSTOMER);
        LedgerEntry credit = wallet.credit(
                Money.ofEgp("100.00"), LedgerEntryType.TOPUP_CARD, "TOPUP-004", null,
                "Top-up", null, UUID.randomUUID(), null, Instant.now());
        Wallet.HoldPlacement placement = wallet.placeHold(
                Money.ofEgp("62.50"), "PAY-004", "idem-hold-4", Instant.now());

        LedgerEntry release = wallet.releaseHold(placement.hold(), UUID.randomUUID(), "PAY-004", Instant.now());

        assertEquals(HoldStatus.RELEASED, placement.hold().getStatus());
        assertEquals(Money.ofEgp("100.00"), wallet.getTotalBalance());
        assertEquals(Money.zero(), wallet.getHeldBalance());
        assertEquals(Money.ofEgp("100.00"), wallet.getAvailableBalance());

        List<LedgerEntry> entries = List.of(credit, placement.ledgerEntry(), release);
        assertTrue(calculator.matchesWallet(wallet, entries));
    }

    @Test
    void shouldComputeAgentCommissionBalanceWithReversalsAndSettlements() {
        Wallet commissionWallet = Wallet.createNew(UUID.randomUUID(), UUID.randomUUID(), WalletType.AGENT_COMMISSION);
        LedgerEntry earned = commissionWallet.credit(
                Money.ofEgp("5.00"), LedgerEntryType.COMMISSION_CREDIT, "PAY-005", null,
                "40% commission", UUID.randomUUID(), null, null, Instant.now());
        LedgerEntry reversed = commissionWallet.debit(
                Money.ofEgp("1.00"), LedgerEntryType.COMMISSION_REVERSAL, "PAY-005",
                "Commission reversal on refund", UUID.randomUUID(), UUID.randomUUID(), Instant.now());
        LedgerEntry settled = commissionWallet.debit(
                Money.ofEgp("2.50"), LedgerEntryType.COMMISSION_SETTLEMENT_DEBIT, "SETTLE-001",
                "Agent commission settlement", null, null, Instant.now());

        assertEquals(Money.ofEgp("1.50"), commissionWallet.getTotalBalance());
        assertTrue(calculator.matchesWallet(commissionWallet, List.of(earned, reversed, settled)));
    }

    @Test
    void shouldReconcileAgentFloatReplenishmentAndCashTopUpDebits() {
        Wallet floatWallet = Wallet.createNew(UUID.randomUUID(), UUID.randomUUID(), WalletType.AGENT_FLOAT);
        LedgerEntry replenished = floatWallet.credit(
                Money.ofEgp("1000.00"), LedgerEntryType.FLOAT_REPLENISHMENT_CREDIT, "REPL-001", "idem-repl-1",
                "Agent float replenishment", null, UUID.randomUUID(), null, Instant.now());
        LedgerEntry cashTopUpDebit = floatWallet.debit(
                Money.ofEgp("350.00"), LedgerEntryType.FLOAT_TOPUP_DEBIT, "TOPUP-CASH-001",
                "Cash top-up float deduction", null, null, Instant.now());

        assertEquals(Money.ofEgp("650.00"), floatWallet.getTotalBalance());
        assertEquals(Money.ofEgp("650.00"), floatWallet.getAvailableBalance());
        assertTrue(calculator.matchesWallet(floatWallet, List.of(replenished, cashTopUpDebit)));

        assertThrows(IllegalStateException.class, () ->
                floatWallet.debit(Money.ofEgp("700.00"), LedgerEntryType.FLOAT_TOPUP_DEBIT, "TOPUP-CASH-002",
                        "Exceeds float", null, null, Instant.now()));
    }

    @Test
    void shouldRejectOperationsOnFrozenWalletOrMismatchedHold() {
        Wallet frozenWallet = new Wallet(
                UUID.randomUUID(), UUID.randomUUID(), WalletType.CUSTOMER, "EGP",
                Money.ofEgp("100.00"), Money.zero(), WalletStatus.FROZEN, 0L, Instant.now());
        assertThrows(IllegalStateException.class,
                () -> frozenWallet.placeHold(Money.ofEgp("10.00"), "PAY-FROZEN", null, Instant.now()));

        Wallet otherWallet = Wallet.createNew(UUID.randomUUID(), UUID.randomUUID(), WalletType.CUSTOMER);
        Hold foreignHold = Hold.place(UUID.randomUUID(), Money.ofEgp("10.00"), Instant.now());
        assertThrows(IllegalArgumentException.class,
                () -> otherWallet.releaseHold(foreignHold, UUID.randomUUID(), "PAY-FOREIGN", Instant.now()));
    }
}