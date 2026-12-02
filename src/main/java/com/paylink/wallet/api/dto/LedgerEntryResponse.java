package com.paylink.wallet.api.dto;

import com.paylink.shared.domain.enums.SharedEnums.LedgerEntryType;
import com.paylink.wallet.infrastructure.persistence.LedgerEntryEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LedgerEntryResponse(
        UUID entryId,
        UUID walletId,
        UUID paymentId,
        UUID topUpId,
        UUID refundId,
        LedgerEntryType entryType,
        BigDecimal amountEgp,
        String reference,
        String description,
        Instant occurredAt
) {
    public static LedgerEntryResponse from(LedgerEntryEntity e) {
        return new LedgerEntryResponse(
                e.getEntryId(), e.getWalletId(), e.getPaymentId(),
                e.getTopUpId(), e.getRefundId(), e.getEntryType(),
                e.getAmountEgp(), e.getReference(), e.getDescription(), e.getOccurredAt()
        );
    }
}