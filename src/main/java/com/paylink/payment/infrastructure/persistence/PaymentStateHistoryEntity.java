package com.paylink.payment.infrastructure.persistence;

import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.util.UUID;

@Entity
@Immutable
@Table(name = "payment_state_history")
public class PaymentStateHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "history_id", nullable = false, updatable = false)
    private UUID historyId;

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_state", length = 30, updatable = false)
    private PaymentStatus previousState;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_state", nullable = false, length = 30, updatable = false)
    private PaymentStatus newState;

    @Column(name = "reason", nullable = false, columnDefinition = "text", updatable = false)
    private String reason;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    protected PaymentStateHistoryEntity() {
    }

    public PaymentStateHistoryEntity(
            UUID paymentId,
            PaymentStatus previousState,
            PaymentStatus newState,
            String reason,
            Instant changedAt
    ) {
        this.paymentId = paymentId;
        this.previousState = previousState;
        this.newState = newState;
        this.reason = reason;
        this.changedAt = changedAt;
    }

    public UUID getHistoryId() {
        return historyId;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public PaymentStatus getPreviousState() {
        return previousState;
    }

    public PaymentStatus getNewState() {
        return newState;
    }

    public String getReason() {
        return reason;
    }

    public Instant getChangedAt() {
        return changedAt;
    }
}