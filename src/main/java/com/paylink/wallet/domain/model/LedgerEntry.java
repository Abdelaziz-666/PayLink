package com.paylink.wallet.domain.model;

import com.paylink.shared.domain.enums.SharedEnums.LedgerEntryType;
import com.paylink.shared.domain.vo.Money;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record LedgerEntry(
        UUID entryId,
        UUID walletId,
        UUID paymentId,
        UUID topUpId,
        UUID refundId,
        LedgerEntryType entryType,
        Money amount,
        String reference,
        String idempotencyKey,
        String description,
        Instant occurredAt
) {
    public LedgerEntry {
        Objects.requireNonNull(entryId, "entryId cannot be null");
        Objects.requireNonNull(walletId, "walletId cannot be null");
        Objects.requireNonNull(entryType, "entryType cannot be null");
        Objects.requireNonNull(amount, "amount cannot be null");
        Objects.requireNonNull(reference, "reference cannot be null");
        Objects.requireNonNull(description, "description cannot be null");
        Objects.requireNonNull(occurredAt, "occurredAt cannot be null");
        if (!amount.isPositive()) {
            throw new IllegalArgumentException("Ledger entry amount must be positive");
        }
    }

    public static LedgerEntry record(
            UUID walletId,
            UUID paymentId,
            UUID topUpId,
            UUID refundId,
            LedgerEntryType entryType,
            Money amount,
            String reference,
            String idempotencyKey,
            String description,
            Instant occurredAt
    ) {
        return new LedgerEntry(
                UUID.randomUUID(),
                walletId,
                paymentId,
                topUpId,
                refundId,
                entryType,
                amount,
                reference,
                idempotencyKey,
                description,
                occurredAt
        );
    }
}