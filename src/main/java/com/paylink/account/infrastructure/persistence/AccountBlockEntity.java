package com.paylink.account.infrastructure.persistence;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "account_blocks")
public class AccountBlockEntity {

    @Id
    @Column(name = "block_id", nullable = false, updatable = false)
    private UUID blockId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "blocked_by_user_id", updatable = false)
    private UUID blockedByUserId;

    @Column(name = "unblocked_by_user_id")
    private UUID unblockedByUserId;

    @Column(name = "trigger_type", nullable = false, updatable = false, length = 30)
    private String triggerType;

    @Column(name = "reason", nullable = false, updatable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "blocked_at", nullable = false, updatable = false)
    private Instant blockedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "unblocked_at")
    private Instant unblockedAt;

    protected AccountBlockEntity() {
    }

    public AccountBlockEntity(
            UUID blockId,
            UUID userId,
            UUID blockedByUserId,
            String triggerType,
            String reason,
            String status,
            Instant blockedAt,
            Instant expiresAt
    ) {
        this.blockId = blockId;
        this.userId = userId;
        this.blockedByUserId = blockedByUserId;
        this.triggerType = triggerType;
        this.reason = reason;
        this.status = status;
        this.blockedAt = blockedAt;
        this.expiresAt = expiresAt;
    }

    public UUID getBlockId() { return blockId; }
    public UUID getUserId() { return userId; }
    public UUID getBlockedByUserId() { return blockedByUserId; }
    public UUID getUnblockedByUserId() { return unblockedByUserId; }
    public void setUnblockedByUserId(UUID unblockedByUserId) { this.unblockedByUserId = unblockedByUserId; }
    public String getTriggerType() { return triggerType; }
    public String getReason() { return reason; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getBlockedAt() { return blockedAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getUnblockedAt() { return unblockedAt; }
    public void setUnblockedAt(Instant unblockedAt) { this.unblockedAt = unblockedAt; }
}
