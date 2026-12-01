package com.paylink.wallet.domain.model;

import com.paylink.shared.domain.enums.SharedEnums.LedgerEntryType;
import com.paylink.shared.domain.enums.SharedEnums.WalletType;
import com.paylink.shared.domain.vo.Money;
import com.paylink.wallet.domain.enums.WalletStatus;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class Wallet {

    public record HoldPlacement(Hold hold, LedgerEntry ledgerEntry) {}

    private final UUID walletId;
    private final UUID userId;
    private final WalletType walletType;
    private final String currency;
    private Money totalBalance;
    private Money heldBalance;
    private WalletStatus status;
    private final Long version;
    private final Instant createdAt;

    public Wallet(
            UUID walletId,
            UUID userId,
            WalletType walletType,
            String currency,
            Money totalBalance,
            Money heldBalance,
            WalletStatus status,
            Long version,
            Instant createdAt
    ) {
        this.walletId = Objects.requireNonNull(walletId, "walletId cannot be null");
        this.userId = userId;
        this.walletType = Objects.requireNonNull(walletType, "walletType cannot be null");
        this.currency = (currency == null || currency.isBlank()) ? Money.DEFAULT_CURRENCY : currency;
        this.totalBalance = Objects.requireNonNull(totalBalance, "totalBalance cannot be null");
        this.heldBalance = Objects.requireNonNull(heldBalance, "heldBalance cannot be null");
        this.status = Objects.requireNonNull(status, "status cannot be null");
        this.version = version == null ? 0L : version;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt cannot be null");

        if (this.totalBalance.isLessThan(Money.zero()) || this.heldBalance.isLessThan(Money.zero())) {
            throw new IllegalArgumentException("Wallet balances cannot be negative");
        }
        if (this.heldBalance.isGreaterThan(this.totalBalance)) {
            throw new IllegalStateException("Held balance cannot exceed total balance");
        }
    }

    public static Wallet createNew(UUID walletId, UUID userId, WalletType walletType) {
        return new Wallet(
                walletId,
                userId,
                walletType,
                Money.DEFAULT_CURRENCY,
                Money.zero(),
                Money.zero(),
                WalletStatus.ACTIVE,
                0L,
                Instant.now()
        );
    }

    public Money getAvailableBalance() {
        return totalBalance.subtract(heldBalance);
    }

    public LedgerEntry credit(
            Money amount,
            LedgerEntryType entryType,
            String reference,
            String idempotencyKey,
            String description,
            UUID paymentId,
            UUID topUpId,
            UUID refundId,
            Instant occurredAt
    ) {
        assertActive();
        assertPositive(amount);
        this.totalBalance = this.totalBalance.add(amount);
        return new LedgerEntry(
                UUID.randomUUID(),
                this.walletId,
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

    public LedgerEntry debit(
            Money amount,
            LedgerEntryType entryType,
            String reference,
            String description,
            UUID paymentId,
            UUID refundId,
            Instant occurredAt
    ) {
        assertActive();
        assertPositive(amount);
        if (getAvailableBalance().isLessThan(amount)) {
            throw new IllegalStateException("Insufficient available balance for debit");
        }
        this.totalBalance = this.totalBalance.subtract(amount);
        return new LedgerEntry(
                UUID.randomUUID(),
                this.walletId,
                paymentId,
                null,
                refundId,
                entryType,
                amount,
                reference,
                null,
                description,
                occurredAt
        );
    }

    public HoldPlacement placeHold(Money amount, String reference, String idempotencyKey, Instant occurredAt) {
        assertActive();
        assertPositive(amount);
        if (getAvailableBalance().isLessThan(amount)) {
            throw new IllegalStateException("Insufficient available balance to place hold");
        }

        this.heldBalance = this.heldBalance.add(amount);
        Hold hold = Hold.place(this.walletId, amount, occurredAt);
        LedgerEntry entry = new LedgerEntry(
                UUID.randomUUID(),
                this.walletId,
                null,
                null,
                null,
                LedgerEntryType.HOLD_PLACED,
                amount,
                reference,
                idempotencyKey,
                "Hold placed for payment " + reference,
                occurredAt
        );
        return new HoldPlacement(hold, entry);
    }

    public LedgerEntry captureHold(Hold hold, UUID paymentId, String reference, Instant occurredAt) {
        Objects.requireNonNull(hold, "hold cannot be null");
        if (!hold.getWalletId().equals(this.walletId)) {
            throw new IllegalArgumentException("Hold does not belong to this wallet");
        }
        Money amount = hold.getAmount();
        if (this.heldBalance.isLessThan(amount) || this.totalBalance.isLessThan(amount)) {
            throw new IllegalStateException("Inconsistent wallet balance during hold capture");
        }

        hold.capture();
        this.heldBalance = this.heldBalance.subtract(amount);
        this.totalBalance = this.totalBalance.subtract(amount);

        return new LedgerEntry(
                UUID.randomUUID(),
                this.walletId,
                paymentId,
                null,
                null,
                LedgerEntryType.PAYMENT_DEBIT,
                amount,
                reference,
                null,
                "Captured held funds for payment " + reference,
                occurredAt
        );
    }

    public LedgerEntry releaseHold(Hold hold, UUID paymentId, String reference, Instant occurredAt) {
        Objects.requireNonNull(hold, "hold cannot be null");
        if (!hold.getWalletId().equals(this.walletId)) {
            throw new IllegalArgumentException("Hold does not belong to this wallet");
        }
        Money amount = hold.getAmount();
        if (this.heldBalance.isLessThan(amount)) {
            throw new IllegalStateException("Inconsistent held balance during hold release");
        }

        hold.release();
        this.heldBalance = this.heldBalance.subtract(amount);

        return new LedgerEntry(
                UUID.randomUUID(),
                this.walletId,
                paymentId,
                null,
                null,
                LedgerEntryType.HOLD_RELEASED,
                amount,
                reference,
                null,
                "Released held funds for payment " + reference,
                occurredAt
        );
    }

    private void assertActive() {
        if (this.status != WalletStatus.ACTIVE) {
            throw new IllegalStateException("Wallet is not active: " + this.status);
        }
    }

    private void assertPositive(Money amount) {
        Objects.requireNonNull(amount, "amount cannot be null");
        if (!amount.isPositive()) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
    }

    public UUID getWalletId() {
        return walletId;
    }

    public UUID getUserId() {
        return userId;
    }

    public WalletType getWalletType() {
        return walletType;
    }

    public String getCurrency() {
        return currency;
    }

    public Money getTotalBalance() {
        return totalBalance;
    }

    public Money getHeldBalance() {
        return heldBalance;
    }

    public WalletStatus getStatus() {
        return status;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}