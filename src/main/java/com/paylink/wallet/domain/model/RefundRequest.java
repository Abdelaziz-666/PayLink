package com.paylink.wallet.domain.model;

import com.paylink.shared.domain.vo.Money;
import com.paylink.wallet.domain.enums.RefundStatus;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class RefundRequest {

    private final UUID refundId;
    private final UUID paymentId;
    private final String paymentReference;
    private final UUID requestedByUserId;
    private final UUID agentId;
    private UUID reviewedBySupportId;
    private final Money refundAmount;
    private final Money reversedCommission;
    private RefundStatus status;
    private final String reason;
    private String reviewNote;
    private final Instant createdAt;
    private Instant reviewedAt;

    public RefundRequest(
            UUID refundId,
            UUID paymentId,
            UUID requestedByUserId,
            UUID reviewedBySupportId,
            Money refundAmount,
            Money reversedCommission,
            RefundStatus status,
            String reason,
            String reviewNote,
            Instant createdAt,
            Instant reviewedAt
    ) {
        this(refundId, paymentId, null, requestedByUserId, null, reviewedBySupportId,
                refundAmount, reversedCommission, status, reason, reviewNote, createdAt, reviewedAt);
    }

    public RefundRequest(
            UUID refundId,
            UUID paymentId,
            String paymentReference,
            UUID requestedByUserId,
            UUID agentId,
            UUID reviewedBySupportId,
            Money refundAmount,
            Money reversedCommission,
            RefundStatus status,
            String reason,
            String reviewNote,
            Instant createdAt,
            Instant reviewedAt
    ) {
        this.refundId = Objects.requireNonNull(refundId, "refundId cannot be null");
        this.paymentId = Objects.requireNonNull(paymentId, "paymentId cannot be null");
        this.paymentReference = paymentReference;
        this.requestedByUserId = Objects.requireNonNull(requestedByUserId, "requestedByUserId cannot be null");
        this.agentId = agentId;
        this.reviewedBySupportId = reviewedBySupportId;
        this.refundAmount = Objects.requireNonNull(refundAmount, "refundAmount cannot be null");
        this.reversedCommission = Objects.requireNonNull(reversedCommission, "reversedCommission cannot be null");
        this.status = Objects.requireNonNull(status, "status cannot be null");
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("reason cannot be blank");
        }
        this.reason = reason.trim();
        this.reviewNote = reviewNote;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt cannot be null");
        this.reviewedAt = reviewedAt;

        if (!refundAmount.isPositive()) {
            throw new IllegalArgumentException("refundAmount must be greater than zero");
        }
        if (reversedCommission.isLessThan(Money.zero())) {
            throw new IllegalArgumentException("reversedCommission cannot be negative");
        }
    }

    public static RefundRequest createPending(
            UUID paymentId,
            UUID requestedByUserId,
            Money refundAmount,
            Money reversedCommission,
            String reason,
            Instant createdAt
    ) {
        return createPending(paymentId, null, requestedByUserId, null, refundAmount, reversedCommission, reason, createdAt);
    }

    public static RefundRequest createPending(
            UUID paymentId,
            String paymentReference,
            UUID requestedByUserId,
            UUID agentId,
            Money refundAmount,
            Money reversedCommission,
            String reason,
            Instant createdAt
    ) {
        return new RefundRequest(
                UUID.randomUUID(),
                paymentId,
                paymentReference,
                requestedByUserId,
                agentId,
                null,
                refundAmount,
                reversedCommission,
                RefundStatus.PENDING,
                reason,
                null,
                createdAt,
                null
        );
    }

    public void approve(UUID supportUserId, String reviewNote, Instant reviewedAt) {
        Objects.requireNonNull(supportUserId, "supportUserId cannot be null");
        Objects.requireNonNull(reviewedAt, "reviewedAt cannot be null");
        assertPending("approve");
        this.status = RefundStatus.APPROVED;
        this.reviewedBySupportId = supportUserId;
        this.reviewNote = reviewNote;
        this.reviewedAt = reviewedAt;
    }

    public void reject(UUID supportUserId, String reviewNote, Instant reviewedAt) {
        Objects.requireNonNull(supportUserId, "supportUserId cannot be null");
        Objects.requireNonNull(reviewedAt, "reviewedAt cannot be null");
        assertPending("reject");
        this.status = RefundStatus.REJECTED;
        this.reviewedBySupportId = supportUserId;
        this.reviewNote = reviewNote;
        this.reviewedAt = reviewedAt;
    }

    public boolean hasCommissionToReverse() {
        return this.reversedCommission.isPositive();
    }

    private void assertPending(String action) {
        if (this.status != RefundStatus.PENDING) {
            throw new IllegalStateException("Cannot " + action + " refund request in status: " + this.status);
        }
    }

    public UUID getRefundId() {
        return refundId;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public UUID getRequestedByUserId() {
        return requestedByUserId;
    }

    public UUID getAgentId() {
        return agentId;
    }

    public UUID getReviewedBySupportId() {
        return reviewedBySupportId;
    }

    public Money getRefundAmount() {
        return refundAmount;
    }

    public Money getReversedCommission() {
        return reversedCommission;
    }

    public RefundStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public String getReviewNote() {
        return reviewNote;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }
}