package com.paylink.reconciliation.domain.model;

import com.paylink.shared.domain.vo.Money;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public record ParsedSettlementFile(
        String billerCode,
        String fileName,
        LocalDate settlementDate,
        boolean complete,
        List<SettlementRecord> records,
        Money totalAmount
) {
    public ParsedSettlementFile {
        if (billerCode == null || billerCode.isBlank()) {
            throw new IllegalArgumentException("billerCode is required");
        }
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("fileName is required");
        }
        Objects.requireNonNull(settlementDate, "settlementDate is required");
        records = records != null ? List.copyOf(records) : List.of();
        totalAmount = totalAmount != null
                ? totalAmount
                : records.stream().map(SettlementRecord::amount).reduce(Money.zero(), Money::add);
    }
}
