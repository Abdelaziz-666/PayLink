package com.paylink.audit.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Immutable
@Table(name = "audit_logs")
public class AuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "audit_id", updatable = false, nullable = false)
    private UUID auditId;

    @Column(name = "actor_user_id", updatable = false)
    private UUID actorUserId;

    @Column(name = "ledger_entry_id", unique = true, updatable = false)
    private UUID ledgerEntryId;

    @Column(name = "actor_type", nullable = false, length = 20, updatable = false)
    private String actorType;

    @Column(name = "action_type", nullable = false, length = 80, updatable = false)
    private String actionType;

    @Column(name = "entity_type", nullable = false, length = 80, updatable = false)
    private String entityType;

    @Column(name = "entity_id", nullable = false, updatable = false)
    private UUID entityId;

    @Column(name = "amount_egp", precision = 14, scale = 2, updatable = false)
    private BigDecimal amountEgp;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "old_value", columnDefinition = "jsonb", updatable = false)
    private Map<String, Object> oldValue;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "new_value", columnDefinition = "jsonb", updatable = false)
    private Map<String, Object> newValue;

    @Column(name = "reason", columnDefinition = "text", updatable = false)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AuditLogEntity() {
    }

    public AuditLogEntity(
            UUID actorUserId,
            UUID ledgerEntryId,
            String actorType,
            String actionType,
            String entityType,
            UUID entityId,
            BigDecimal amountEgp,
            Map<String, Object> oldValue,
            Map<String, Object> newValue,
            String reason,
            Instant createdAt
    ) {
        this.actorUserId = actorUserId;
        this.ledgerEntryId = ledgerEntryId;
        this.actorType = actorType;
        this.actionType = actionType;
        this.entityType = entityType;
        this.entityId = entityId;
        this.amountEgp = amountEgp;
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.reason = reason;
        this.createdAt = createdAt;
    }

    public UUID getAuditId() {
        return auditId;
    }

    public UUID getActorUserId() {
        return actorUserId;
    }

    public UUID getLedgerEntryId() {
        return ledgerEntryId;
    }

    public String getActorType() {
        return actorType;
    }

    public String getActionType() {
        return actionType;
    }

    public String getEntityType() {
        return entityType;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public BigDecimal getAmountEgp() {
        return amountEgp;
    }

    public Map<String, Object> getOldValue() {
        return oldValue;
    }

    public Map<String, Object> getNewValue() {
        return newValue;
    }

    public String getReason() {
        return reason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}