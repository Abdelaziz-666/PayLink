package com.paylink.reconciliation.api.dto;

import com.paylink.reconciliation.domain.enums.DiscrepancyType;
import com.paylink.reconciliation.domain.enums.ReconciliationItemStatus;
import com.paylink.reconciliation.infrastructure.persistence.ReconciliationItemEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ReconciliationItemResponse(
        UUID itemId,
        UUID reportId,
        UUID paymentId,
        String externalReference,
        DiscrepancyType discrepancyType,
        BigDecimal fileAmountEgp,
        BigDecimal systemAmountEgp,
        ReconciliationItemStatus status,
        String differenceReason,
        Instant resolvedAt
) {
    public static ReconciliationItemResponse from(ReconciliationItemEntity entity) {
        return new ReconciliationItemResponse(
                entity.getItemId(),
                entity.getReportId(),
                entity.getPaymentId(),
                entity.getExternalReference(),
                entity.getDiscrepancyType(),
                entity.getFileAmountEgp(),
                entity.getSystemAmountEgp(),
                entity.getStatus(),
                entity.getDifferenceReason(),
                entity.getResolvedAt()
        );
    }
}
