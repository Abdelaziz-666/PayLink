package com.paylink.reconciliation.infrastructure.parser;

import com.paylink.reconciliation.domain.model.ParsedSettlementFile;

import java.time.LocalDate;

public interface SettlementFileParser {

    boolean supports(String billerCode);

    ParsedSettlementFile parse(
            String billerCode,
            String fileName,
            LocalDate settlementDate,
            String content,
            boolean isComplete
    );
}
