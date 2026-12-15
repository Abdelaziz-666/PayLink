package com.paylink.reconciliation.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "settlement_files")
public class SettlementFileEntity {

    @Id
    @Column(name = "file_id", nullable = false, updatable = false)
    private UUID fileId;

    @Column(name = "biller_id", nullable = false, updatable = false)
    private UUID billerId;

    @Column(name = "file_name", nullable = false, unique = true, length = 255, updatable = false)
    private String fileName;

    @Column(name = "settlement_date", nullable = false, updatable = false)
    private LocalDate settlementDate;

    @Column(name = "record_count", nullable = false, updatable = false)
    private int recordCount;

    @Column(name = "total_amount_egp", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal totalAmountEgp;

    @Column(name = "is_complete", nullable = false, updatable = false)
    private boolean complete;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    protected SettlementFileEntity() {
    }

    public SettlementFileEntity(
            UUID fileId,
            UUID billerId,
            String fileName,
            LocalDate settlementDate,
            int recordCount,
            BigDecimal totalAmountEgp,
            boolean complete,
            Instant receivedAt
    ) {
        this.fileId = fileId;
        this.billerId = billerId;
        this.fileName = fileName;
        this.settlementDate = settlementDate;
        this.recordCount = recordCount;
        this.totalAmountEgp = totalAmountEgp;
        this.complete = complete;
        this.receivedAt = receivedAt;
    }

    public UUID getFileId() { return fileId; }
    public UUID getBillerId() { return billerId; }
    public String getFileName() { return fileName; }
    public LocalDate getSettlementDate() { return settlementDate; }
    public int getRecordCount() { return recordCount; }
    public BigDecimal getTotalAmountEgp() { return totalAmountEgp; }
    public boolean isComplete() { return complete; }
    public Instant getReceivedAt() { return receivedAt; }
}
