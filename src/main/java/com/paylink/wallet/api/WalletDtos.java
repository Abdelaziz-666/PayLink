package com.paylink.wallet.api;

import com.paylink.shared.domain.enums.SharedEnums.LedgerEntryType;
import com.paylink.wallet.domain.enums.RefundStatus;
import com.paylink.wallet.infrastructure.persistence.LedgerEntryEntity;
import com.paylink.wallet.infrastructure.persistence.RefundRequestEntity;
import com.paylink.wallet.infrastructure.persistence.TopUpTransactionEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class WalletDtos {
    private WalletDtos() {}

    public record TopUpRequest(UUID initiatedByUserId, String fundingChannel, BigDecimal amountEgp, String externalReference) {}
    public record CreateRefundRequest(String paymentReference, UUID requestedByUserId, String reason) {}
    public record ApproveRefundRequest(UUID supportUserId, String reviewNote, String paymentReference, UUID agentId) {}
    public record RejectRefundRequest(UUID supportUserId, String reviewNote) {}

    public record LedgerEntryResponse(UUID entryId, UUID walletId, UUID paymentId, UUID topUpId, UUID refundId, LedgerEntryType entryType, BigDecimal amountEgp, String reference, String description, Instant occurredAt) {
        public static LedgerEntryResponse from(LedgerEntryEntity e) {
            return new LedgerEntryResponse(e.getEntryId(), e.getWalletId(), e.getPaymentId(), e.getTopUpId(), e.getRefundId(), e.getEntryType(), e.getAmountEgp(), e.getReference(), e.getDescription(), e.getOccurredAt());
        }
    }

    public record TopUpResponse(UUID topUpId, UUID walletId, UUID initiatedByUserId, String fundingChannel, BigDecimal amountEgp, String externalReference, String status, Instant createdAt) {
        public static TopUpResponse from(TopUpTransactionEntity e) {
            return new TopUpResponse(e.getTopUpId(), e.getWalletId(), e.getInitiatedByUserId(), e.getFundingChannel(), e.getAmountEgp(), e.getExternalReference(), e.getStatus(), e.getCreatedAt());
        }
    }

    public record RefundResponse(UUID refundId, UUID paymentId, UUID requestedByUserId, UUID reviewedBySupportId, BigDecimal refundAmountEgp, BigDecimal reversedCommissionEgp, RefundStatus status, String reason, String reviewNote, Instant createdAt, Instant reviewedAt) {
        public static RefundResponse from(RefundRequestEntity e) {
            return new RefundResponse(e.getRefundId(), e.getPaymentId(), e.getRequestedByUserId(), e.getReviewedBySupportId(), e.getRefundAmountEgp(), e.getReversedCommissionEgp(), e.getStatus(), e.getReason(), e.getReviewNote(), e.getCreatedAt(), e.getReviewedAt());
        }
    }
}