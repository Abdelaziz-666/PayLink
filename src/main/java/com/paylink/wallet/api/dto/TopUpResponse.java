package com.paylink.wallet.api.dto;

import com.paylink.wallet.infrastructure.persistence.TopUpTransactionEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TopUpResponse(
        UUID topUpId,
        UUID walletId,
        UUID initiatedByUserId,
        String fundingChannel,
        BigDecimal amountEgp,
        String externalReference,
        String status,
        Instant createdAt
) {
    public static TopUpResponse from(TopUpTransactionEntity e) {
        return new TopUpResponse(
                e.getTopUpId(), e.getWalletId(), e.getInitiatedByUserId(),
                e.getFundingChannel(), e.getAmountEgp(), e.getExternalReference(),
                e.getStatus(), e.getCreatedAt()
        );
    }
}