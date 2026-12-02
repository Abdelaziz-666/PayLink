package com.paylink.wallet.api.dto;

import com.paylink.wallet.domain.enums.RefundStatus;
import com.paylink.wallet.infrastructure.persistence.RefundRequestEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record RefundResponse(
        UUID refundId,
        UUID paymentId,
        String paymentReference,
        UUID requestedByUserId,
        UUID agentId,
        UUID reviewedBySupportId,
        BigDecimal refundAmountEgp,
        BigDecimal reversedCommissionEgp,
        RefundStatus status,
        String reason,
        String reviewNote,
        Instant createdAt,
        Instant reviewedAt
) {
    public static RefundResponse from(RefundRequestEntity e) {
        return new RefundResponse(
                e.getRefundId(), e.getPaymentId(), e.getPaymentReference(),
                e.getRequestedByUserId(), e.getAgentId(), e.getReviewedBySupportId(),
                e.getRefundAmountEgp(), e.getReversedCommissionEgp(), e.getStatus(),
                e.getReason(), e.getReviewNote(), e.getCreatedAt(), e.getReviewedAt()
        );
    }
}