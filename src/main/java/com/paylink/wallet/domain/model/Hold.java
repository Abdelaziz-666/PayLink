package com.paylink.wallet.domain.model;

import com.paylink.shared.domain.vo.Money;
import com.paylink.wallet.domain.enums.HoldStatus;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class Hold {
    private final UUID holdId;
    private final UUID walletId;
    private final Money amount;
    private HoldStatus status;
    private final Instant placedAt;

    public Hold(UUID holdId, UUID walletId, Money amount, HoldStatus status, Instant placedAt) {
        this.holdId = Objects.requireNonNull(holdId, "holdId cannot be null");
        this.walletId = Objects.requireNonNull(walletId, "walletId cannot be null");
        this.amount = Objects.requireNonNull(amount, "amount cannot be null");
        this.status = Objects.requireNonNull(status, "status cannot be null");
        this.placedAt = Objects.requireNonNull(placedAt, "placedAt cannot be null");
        if (!amount.isPositive()) {
            throw new IllegalArgumentException("Hold amount must be positive");
        }
    }

    public static Hold place(UUID walletId, Money amount, Instant placedAt) {
        return new Hold(UUID.randomUUID(), walletId, amount, HoldStatus.ACTIVE, placedAt);
    }

    public boolean isActive() {
        return this.status == HoldStatus.ACTIVE;
    }

    public void capture() {
        if (!isActive()) {
            throw new IllegalStateException("Cannot capture hold in status: " + status);
        }
        this.status = HoldStatus.CAPTURED;
    }

    public void release() {
        if (!isActive()) {
            throw new IllegalStateException("Cannot release hold in status: " + status);
        }
        this.status = HoldStatus.RELEASED;
    }

    public UUID getHoldId() {
        return holdId;
    }

    public UUID getWalletId() {
        return walletId;
    }

    public Money getAmount() {
        return amount;
    }

    public HoldStatus getStatus() {
        return status;
    }

    public Instant getPlacedAt() {
        return placedAt;
    }
}