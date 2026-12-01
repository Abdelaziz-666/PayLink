package com.paylink.wallet.infrastructure.persistence;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "top_up_transactions")
public class TopUpTransactionEntity {

    @Id
    @Column(name = "top_up_id", nullable = false, updatable = false)
    private UUID topUpId;

    @Column(name = "wallet_id", nullable = false, updatable = false)
    private UUID walletId;

    @Column(name = "initiated_by_user_id", nullable = false, updatable = false)
    private UUID initiatedByUserId;

    @Column(name = "funding_channel", nullable = false, updatable = false, length = 30)
    private String fundingChannel;

    @Column(name = "amount_egp", nullable = false, updatable = false, precision = 14, scale = 2)
    private BigDecimal amountEgp;

    @Column(name = "external_reference", nullable = false, unique = true, updatable = false, length = 120)
    private String externalReference;

    @Column(name = "status", nullable = false, updatable = false, length = 20)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TopUpTransactionEntity() {
    }

    public TopUpTransactionEntity(
            UUID topUpId,
            UUID walletId,
            UUID initiatedByUserId,
            String fundingChannel,
            BigDecimal amountEgp,
            String externalReference,
            String status,
            Instant createdAt
    ) {
        this.topUpId = topUpId;
        this.walletId = walletId;
        this.initiatedByUserId = initiatedByUserId;
        this.fundingChannel = fundingChannel;
        this.amountEgp = amountEgp;
        this.externalReference = externalReference;
        this.status = status;
        this.createdAt = createdAt;
    }

    public UUID getTopUpId() { return topUpId; }
    public UUID getWalletId() { return walletId; }
    public UUID getInitiatedByUserId() { return initiatedByUserId; }
    public String getFundingChannel() { return fundingChannel; }
    public BigDecimal getAmountEgp() { return amountEgp; }
    public String getExternalReference() { return externalReference; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
