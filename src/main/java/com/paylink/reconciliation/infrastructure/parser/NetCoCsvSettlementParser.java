package com.paylink.reconciliation.infrastructure.parser;

import com.paylink.reconciliation.domain.model.ParsedSettlementFile;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class NetCoCsvSettlementParser implements SettlementFileParser {

    @Override
    public boolean supports(String billerCode) {
        return "NETCO".equalsIgnoreCase(billerCode);
    }

    @Override
    public ParsedSettlementFile parse(
            String billerCode,
            String fileName,
            LocalDate settlementDate,
            String content,
            boolean isComplete
    ) {
        return SettlementParsingSupport.parseCsv(billerCode, fileName, settlementDate, content, isComplete);
    }
}
