package com.paylink.reconciliation.infrastructure.persistence;

import com.paylink.reconciliation.domain.enums.DiscrepancyType;
import com.paylink.reconciliation.domain.enums.ReconciliationItemStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reconciliation_items")
public class ReconciliationItemEntity {

    @Id
    @Column(name = "item_id", nullable = false, updatable = false)
    private UUID itemId;

    @Column(name = "report_id", nullable = false, updatable = false)
    private UUID reportId;

    @Column(name = "payment_id", updatable = false)
    private UUID paymentId;

    @Column(name = "external_reference", nullable = false, length = 120, updatable = false)
    private String externalReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "discrepancy_type", nullable = false, length = 40, updatable = false)
    private DiscrepancyType discrepancyType;

    @Column(name = "file_amount_egp", precision = 14, scale = 2, updatable = false)
    private BigDecimal fileAmountEgp;

    @Column(name = "system_amount_egp", precision = 14, scale = 2, updatable = false)
    private BigDecimal systemAmountEgp;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReconciliationItemStatus status;

    @Column(name = "difference_reason", columnDefinition = "text")
    private String differenceReason;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected ReconciliationItemEntity() {
    }

    public ReconciliationItemEntity(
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
        this.itemId = itemId;
        this.reportId = reportId;
        this.paymentId = paymentId;
        this.externalReference = externalReference;
        this.discrepancyType = discrepancyType;
        this.fileAmountEgp = fileAmountEgp;
        this.systemAmountEgp = systemAmountEgp;
        this.status = status;
        this.differenceReason = differenceReason;
        this.resolvedAt = resolvedAt;
    }

    public void resolve(String resolutionNote, Instant resolvedAt) {
        if (this.status == ReconciliationItemStatus.RESOLVED || this.status == ReconciliationItemStatus.MATCHED) {
            throw new IllegalStateException("Reconciliation item is already finalized: " + this.itemId);
        }
        this.status = ReconciliationItemStatus.RESOLVED;
        if (resolutionNote != null && !resolutionNote.isBlank()) {
            this.differenceReason = (this.differenceReason != null ? this.differenceReason + " | Resolution: " : "")
                    + resolutionNote.trim();
        }
        this.resolvedAt = resolvedAt;
    }

    public UUID getItemId() { return itemId; }
    public UUID getReportId() { return reportId; }
    public UUID getPaymentId() { return paymentId; }
    public String getExternalReference() { return externalReference; }
    public DiscrepancyType getDiscrepancyType() { return discrepancyType; }
    public BigDecimal getFileAmountEgp() { return fileAmountEgp; }
    public BigDecimal getSystemAmountEgp() { return systemAmountEgp; }
    public ReconciliationItemStatus getStatus() { return status; }
    public String getDifferenceReason() { return differenceReason; }
    public Instant getResolvedAt() { return resolvedAt; }
}
