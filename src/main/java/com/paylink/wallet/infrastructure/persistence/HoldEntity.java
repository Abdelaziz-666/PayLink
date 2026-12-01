package com.paylink.wallet.infrastructure.persistence;

import com.paylink.wallet.domain.enums.HoldStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "holds")
public class HoldEntity {

    @Id
    @Column(name = "hold_id", nullable = false, updatable = false)
    private UUID holdId;

    @Column(name = "wallet_id", nullable = false, updatable = false)
    private UUID walletId;

    @Column(name = "amount_egp", nullable = false, updatable = false, precision = 14, scale = 2)
    private BigDecimal amountEgp;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private HoldStatus status;

    @Column(name = "placed_at", nullable = false, updatable = false)
    private Instant placedAt;

    protected HoldEntity() {
    }

    public HoldEntity(UUID holdId, UUID walletId, BigDecimal amountEgp, HoldStatus status, Instant placedAt) {
        this.holdId = holdId;
        this.walletId = walletId;
        this.amountEgp = amountEgp;
        this.status = status;
        this.placedAt = placedAt;
    }

    public UUID getHoldId() { return holdId; }
    public UUID getWalletId() { return walletId; }
    public BigDecimal getAmountEgp() { return amountEgp; }
    public HoldStatus getStatus() { return status; }
    public void setStatus(HoldStatus status) { this.status = status; }
    public Instant getPlacedAt() { return placedAt; }
}
