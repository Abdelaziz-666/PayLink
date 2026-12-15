package com.paylink.reconciliation.domain.model;

import com.paylink.shared.domain.vo.Money;

import java.util.Objects;

public record SettlementRecord(
        String externalReference,
        String billerTxRef,
        Money amount,
        String recordStatus
) {
    public SettlementRecord {
        if (externalReference == null || externalReference.isBlank()) {
            throw new IllegalArgumentException("externalReference is required in settlement record");
        }
        externalReference = externalReference.trim();
        billerTxRef = (billerTxRef != null && !billerTxRef.isBlank()) ? billerTxRef.trim() : null;
        Objects.requireNonNull(amount, "amount is required in settlement record");
        recordStatus = (recordStatus != null && !recordStatus.isBlank()) ? recordStatus.trim().toUpperCase() : "SETTLED";
    }

    public boolean isSettledInFile() {
        return "SETTLED".equals(recordStatus)
                || "SUCCESS".equals(recordStatus)
                || "COMPLETED".equals(recordStatus);
    }
}
