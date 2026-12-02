package com.paylink.wallet.infrastructure.persistence;

import com.paylink.wallet.domain.enums.RefundStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "refund_requests")
public class RefundRequestEntity {

    @Id
    @Column(name = "refund_id", nullable = false, updatable = false)
    private UUID refundId;

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Column(name = "payment_reference", updatable = false, length = 80)
    private String paymentReference;

    @Column(name = "requested_by_user_id", nullable = false, updatable = false)
    private UUID requestedByUserId;

    @Column(name = "agent_id", updatable = false)
    private UUID agentId;

    @Column(name = "reviewed_by_support_id")
    private UUID reviewedBySupportId;

    @Column(name = "refund_amount_egp", nullable = false, updatable = false, precision = 14, scale = 2)
    private BigDecimal refundAmountEgp;

    @Column(name = "reversed_commission_egp", nullable = false, updatable = false, precision = 14, scale = 2)
    private BigDecimal reversedCommissionEgp;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private RefundStatus status;

    @Column(name = "reason", nullable = false, updatable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "review_note", columnDefinition = "TEXT")
    private String reviewNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    protected RefundRequestEntity() {
    }

    public RefundRequestEntity(
            UUID refundId,
            UUID paymentId,
            UUID requestedByUserId,
            BigDecimal refundAmountEgp,
            BigDecimal reversedCommissionEgp,
            RefundStatus status,
            String reason,
            Instant createdAt
    ) {
        this(refundId, paymentId, null, requestedByUserId, null,
                refundAmountEgp, reversedCommissionEgp, status, reason, createdAt);
    }

    public RefundRequestEntity(
            UUID refundId,
            UUID paymentId,
            String paymentReference,
            UUID requestedByUserId,
            UUID agentId,
            BigDecimal refundAmountEgp,
            BigDecimal reversedCommissionEgp,
            RefundStatus status,
            String reason,
            Instant createdAt
    ) {
        this.refundId = refundId;
        this.paymentId = paymentId;
        this.paymentReference = paymentReference;
        this.requestedByUserId = requestedByUserId;
        this.agentId = agentId;
        this.refundAmountEgp = refundAmountEgp;
        this.reversedCommissionEgp = reversedCommissionEgp;
        this.status = status;
        this.reason = reason;
        this.createdAt = createdAt;
    }

    public UUID getRefundId() { return refundId; }
    public UUID getPaymentId() { return paymentId; }
    public String getPaymentReference() { return paymentReference; }
    public UUID getRequestedByUserId() { return requestedByUserId; }
    public UUID getAgentId() { return agentId; }
    public UUID getReviewedBySupportId() { return reviewedBySupportId; }
    public void setReviewedBySupportId(UUID reviewedBySupportId) { this.reviewedBySupportId = reviewedBySupportId; }
    public BigDecimal getRefundAmountEgp() { return refundAmountEgp; }
    public BigDecimal getReversedCommissionEgp() { return reversedCommissionEgp; }
    public RefundStatus getStatus() { return status; }
    public void setStatus(RefundStatus status) { this.status = status; }
    public String getReason() { return reason; }
    public String getReviewNote() { return reviewNote; }
    public void setReviewNote(String reviewNote) { this.reviewNote = reviewNote; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
}