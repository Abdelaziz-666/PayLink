package com.paylink.reconciliation.api.dto;

import com.paylink.reconciliation.application.ReconciliationService.ReconciliationReportDetails;
import com.paylink.reconciliation.domain.enums.ReconciliationReportStatus;
import com.paylink.reconciliation.infrastructure.persistence.ReconciliationReportEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ReconciliationReportResponse(
        UUID reportId,
        UUID fileId,
        UUID billerId,
        UUID generatedByAdminId,
        LocalDate settlementDate,
        int fileRecordCount,
        BigDecimal fileTotalAmountEgp,
        int paylinkRecordCount,
        BigDecimal paylinkTotalAmountEgp,
        int matchedCount,
        int mismatchedCount,
        int resolvedUnknownCount,
        ReconciliationReportStatus status,
        Instant generatedAt,
        List<ReconciliationItemResponse> items
) {
    public static ReconciliationReportResponse from(ReconciliationReportEntity entity, List<ReconciliationItemResponse> items) {
        return new ReconciliationReportResponse(
                entity.getReportId(),
                entity.getFileId(),
                entity.getBillerId(),
                entity.getGeneratedByAdminId(),
                entity.getSettlementDate(),
                entity.getFileRecordCount(),
                entity.getFileTotalAmountEgp(),
                entity.getPaylinkRecordCount(),
                entity.getPaylinkTotalAmountEgp(),
                entity.getMatchedCount(),
                entity.getMismatchedCount(),
                entity.getResolvedUnknownCount(),
                entity.getStatus(),
                entity.getGeneratedAt(),
                items
        );
    }

    public static ReconciliationReportResponse from(ReconciliationReportDetails details) {
        List<ReconciliationItemResponse> items = details.items().stream()
                .map(ReconciliationItemResponse::from)
                .toList();
        return from(details.report(), items);
    }
}
