package com.paylink.reconciliation.infrastructure.persistence;

import com.paylink.reconciliation.domain.enums.ReconciliationReportStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "reconciliation_reports")
public class ReconciliationReportEntity {

    @Id
    @Column(name = "report_id", nullable = false, updatable = false)
    private UUID reportId;

    @Column(name = "file_id", nullable = false, unique = true, updatable = false)
    private UUID fileId;

    @Column(name = "biller_id", nullable = false, updatable = false)
    private UUID billerId;

    @Column(name = "generated_by_admin_id", updatable = false)
    private UUID generatedByAdminId;

    @Column(name = "settlement_date", nullable = false, updatable = false)
    private LocalDate settlementDate;

    @Column(name = "file_record_count", nullable = false, updatable = false)
    private int fileRecordCount;

    @Column(name = "file_total_amount_egp", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal fileTotalAmountEgp;

    @Column(name = "paylink_record_count", nullable = false, updatable = false)
    private int paylinkRecordCount;

    @Column(name = "paylink_total_amount_egp", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal paylinkTotalAmountEgp;

    @Column(name = "matched_count", nullable = false)
    private int matchedCount;

    @Column(name = "mismatched_count", nullable = false)
    private int mismatchedCount;

    @Column(name = "resolved_unknown_count", nullable = false)
    private int resolvedUnknownCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private ReconciliationReportStatus status;

    @Column(name = "generated_at", nullable = false, updatable = false)
    private Instant generatedAt;

    protected ReconciliationReportEntity() {
    }

    public ReconciliationReportEntity(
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
            Instant generatedAt
    ) {
        this.reportId = reportId;
        this.fileId = fileId;
        this.billerId = billerId;
        this.generatedByAdminId = generatedByAdminId;
        this.settlementDate = settlementDate;
        this.fileRecordCount = fileRecordCount;
        this.fileTotalAmountEgp = fileTotalAmountEgp;
        this.paylinkRecordCount = paylinkRecordCount;
        this.paylinkTotalAmountEgp = paylinkTotalAmountEgp;
        this.matchedCount = matchedCount;
        this.mismatchedCount = mismatchedCount;
        this.resolvedUnknownCount = resolvedUnknownCount;
        this.status = status;
        this.generatedAt = generatedAt;
    }

    public void markItemResolved() {
        if (this.mismatchedCount > 0) {
            this.mismatchedCount--;
        }
        if (this.mismatchedCount == 0) {
            this.status = ReconciliationReportStatus.BALANCED;
        }
    }

    public UUID getReportId() { return reportId; }
    public UUID getFileId() { return fileId; }
    public UUID getBillerId() { return billerId; }
    public UUID getGeneratedByAdminId() { return generatedByAdminId; }
    public LocalDate getSettlementDate() { return settlementDate; }
    public int getFileRecordCount() { return fileRecordCount; }
    public BigDecimal getFileTotalAmountEgp() { return fileTotalAmountEgp; }
    public int getPaylinkRecordCount() { return paylinkRecordCount; }
    public BigDecimal getPaylinkTotalAmountEgp() { return paylinkTotalAmountEgp; }
    public int getMatchedCount() { return matchedCount; }
    public int getMismatchedCount() { return mismatchedCount; }
    public int getResolvedUnknownCount() { return resolvedUnknownCount; }
    public ReconciliationReportStatus getStatus() { return status; }
    public Instant getGeneratedAt() { return generatedAt; }
}
