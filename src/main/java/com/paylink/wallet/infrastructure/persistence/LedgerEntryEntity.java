package com.paylink.wallet.infrastructure.persistence;

import com.paylink.shared.domain.enums.SharedEnums.LedgerEntryType;
import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Immutable
@Table(name = "ledger_entries")
public class LedgerEntryEntity {

    @Id
    @Column(name = "entry_id", nullable = false, updatable = false)
    private UUID entryId;

    @Column(name = "wallet_id", nullable = false, updatable = false)
    private UUID walletId;

    @Column(name = "payment_id", updatable = false)
    private UUID paymentId;

    @Column(name = "top_up_id", updatable = false)
    private UUID topUpId;

    @Column(name = "refund_id", updatable = false)
    private UUID refundId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, updatable = false, length = 30)
    private LedgerEntryType entryType;

    @Column(name = "amount_egp", nullable = false, updatable = false, precision = 14, scale = 2)
    private BigDecimal amountEgp;

    @Column(name = "reference", nullable = false, updatable = false, length = 120)
    private String reference;

    @Column(name = "idempotency_key", updatable = false, length = 120)
    private String idempotencyKey;

    @Column(name = "description", nullable = false, updatable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected LedgerEntryEntity() {
    }

    public LedgerEntryEntity(
            UUID entryId,
            UUID walletId,
            UUID paymentId,
            UUID topUpId,
            UUID refundId,
            LedgerEntryType entryType,
            BigDecimal amountEgp,
            String reference,
            String idempotencyKey,
            String description,
            Instant occurredAt
    ) {
        this.entryId = entryId;
        this.walletId = walletId;
        this.paymentId = paymentId;
        this.topUpId = topUpId;
        this.refundId = refundId;
        this.entryType = entryType;
        this.amountEgp = amountEgp;
        this.reference = reference;
        this.idempotencyKey = idempotencyKey;
        this.description = description;
        this.occurredAt = occurredAt;
    }

    public UUID getEntryId() { return entryId; }
    public UUID getWalletId() { return walletId; }
    public UUID getPaymentId() { return paymentId; }
    public UUID getTopUpId() { return topUpId; }
    public UUID getRefundId() { return refundId; }
    public LedgerEntryType getEntryType() { return entryType; }
    public BigDecimal getAmountEgp() { return amountEgp; }
    public String getReference() { return reference; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getDescription() { return description; }
    public Instant getOccurredAt() { return occurredAt; }
}
