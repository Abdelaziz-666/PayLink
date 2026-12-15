package com.paylink.reconciliation.infrastructure.parser;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.reconciliation.domain.model.ParsedSettlementFile;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class ElectroCoJsonSettlementParser implements SettlementFileParser {

    private final ObjectMapper objectMapper;

    public ElectroCoJsonSettlementParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean supports(String billerCode) {
        return "ELECTROCO".equalsIgnoreCase(billerCode);
    }

    @Override
    public ParsedSettlementFile parse(
            String billerCode,
            String fileName,
            LocalDate settlementDate,
            String content,
            boolean isComplete
    ) {
        String trimmed = content != null ? content.trim() : "";
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            return SettlementParsingSupport.parseJson(
                    objectMapper, billerCode, fileName, settlementDate, content, isComplete, "transactions", "records");
        }
        return SettlementParsingSupport.parseCsv(billerCode, fileName, settlementDate, content, isComplete);
    }
}
