package com.paylink.reconciliation.domain.model;

import com.paylink.reconciliation.domain.enums.DiscrepancyType;
import com.paylink.reconciliation.domain.enums.ReconciliationItemStatus;
import com.paylink.reconciliation.domain.enums.ReconciliationReportStatus;
import com.paylink.shared.domain.vo.Money;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ReconciliationDomainModels {

    private ReconciliationDomainModels() {
    }

    public record UnknownResolutionAction(
            UUID paymentId,
            String paymentReference,
            String billerTxRef,
            ResolutionOutcome outcome,
            String reason
    ) {
        public enum ResolutionOutcome {
            COMPLETE,
            FAIL_AND_RELEASE
        }
    }

    public record DiscrepancyItemDraft(
            UUID paymentId,
            String externalReference,
            DiscrepancyType discrepancyType,
            Money fileAmount,
            Money systemAmount,
            ReconciliationItemStatus status,
            String differenceReason,
            Instant resolvedAt
    ) {}

    public record ComparisonResult(
            int fileRecordCount,
            Money fileTotalAmount,
            int paylinkRecordCount,
            Money paylinkTotalAmount,
            int matchedCount,
            int mismatchedCount,
            int resolvedUnknownCount,
            ReconciliationReportStatus reportStatus,
            List<UnknownResolutionAction> unknownResolutions,
            List<DiscrepancyItemDraft> items
    ) {}
}
