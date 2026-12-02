package com.paylink.wallet.infrastructure.persistence;

import com.paylink.shared.domain.enums.SharedEnums.WalletType;
import com.paylink.wallet.domain.enums.WalletStatus;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "wallets")
public class WalletEntity {

    @Id
    @Column(name = "wallet_id", nullable = false, updatable = false)
    private UUID walletId;

    @Column(name = "user_id", updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "wallet_type", nullable = false, updatable = false, length = 30)
    private WalletType walletType;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency", nullable = false, updatable = false, length = 3)
    private String currency;

    @Column(name = "total_balance_egp", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalBalanceEgp;

    @Column(name = "held_balance_egp", nullable = false, precision = 14, scale = 2)
    private BigDecimal heldBalanceEgp;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private WalletStatus status;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected WalletEntity() {
    }

    public WalletEntity(
            UUID walletId,
            UUID userId,
            WalletType walletType,
            String currency,
            BigDecimal totalBalanceEgp,
            BigDecimal heldBalanceEgp,
            WalletStatus status,
            Instant createdAt
    ) {
        this.walletId = walletId;
        this.userId = userId;
        this.walletType = walletType;
        this.currency = currency;
        this.totalBalanceEgp = totalBalanceEgp;
        this.heldBalanceEgp = heldBalanceEgp;
        this.status = status;
        this.createdAt = createdAt;
    }

    public UUID getWalletId() { return walletId; }
    public UUID getUserId() { return userId; }
    public WalletType getWalletType() { return walletType; }
    public String getCurrency() { return currency; }
    public BigDecimal getTotalBalanceEgp() { return totalBalanceEgp; }
    public void setTotalBalanceEgp(BigDecimal totalBalanceEgp) { this.totalBalanceEgp = totalBalanceEgp; }
    public BigDecimal getHeldBalanceEgp() { return heldBalanceEgp; }
    public void setHeldBalanceEgp(BigDecimal heldBalanceEgp) { this.heldBalanceEgp = heldBalanceEgp; }
    public WalletStatus getStatus() { return status; }
    public void setStatus(WalletStatus status) { this.status = status; }
    public Long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
}
