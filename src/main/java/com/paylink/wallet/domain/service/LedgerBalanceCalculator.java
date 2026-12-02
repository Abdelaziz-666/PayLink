package com.paylink.wallet.domain.service;

import com.paylink.shared.domain.vo.Money;
import com.paylink.wallet.domain.model.LedgerEntry;
import com.paylink.wallet.domain.model.Wallet;

import java.util.List;

public class LedgerBalanceCalculator {

    public Money computeTotalBalance(List<LedgerEntry> entries) {
        Money total = Money.zero();
        for (LedgerEntry entry : entries) {
            switch (entry.entryType()) {
                case TOPUP_CARD, TOPUP_AGENT_CASH, COMMISSION_CREDIT, FEE_CREDIT, REFUND_CREDIT, FLOAT_REPLENISHMENT_CREDIT ->
                        total = total.add(entry.amount());
                case PAYMENT_DEBIT, COMMISSION_REVERSAL, FLOAT_TOPUP_DEBIT, COMMISSION_SETTLEMENT_DEBIT ->
                        total = total.subtract(entry.amount());
                case HOLD_PLACED, HOLD_RELEASED -> {
                    // Holds reserve funds without altering total balance
                }
            }
        }
        return total;
    }

    public Money computeHeldBalance(List<LedgerEntry> entries) {
        Money held = Money.zero();
        for (LedgerEntry entry : entries) {
            switch (entry.entryType()) {
                case HOLD_PLACED -> held = held.add(entry.amount());
                case HOLD_RELEASED, PAYMENT_DEBIT -> held = held.subtract(entry.amount());
                default -> {
                    // Non-hold entries do not change held balance
                }
            }
        }
        return held;
    }

    public Money computeAvailableBalance(List<LedgerEntry> entries) {
        return computeTotalBalance(entries).subtract(computeHeldBalance(entries));
    }

    public boolean matchesWallet(Wallet wallet, List<LedgerEntry> entries) {
        return wallet.getTotalBalance().equals(computeTotalBalance(entries))
                && wallet.getHeldBalance().equals(computeHeldBalance(entries));
    }
}