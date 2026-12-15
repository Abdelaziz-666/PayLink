package com.paylink.reconciliation.infrastructure.parser;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.reconciliation.domain.model.ParsedSettlementFile;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class TopUpNetJsonSettlementParser implements SettlementFileParser {

    private final ObjectMapper objectMapper;

    public TopUpNetJsonSettlementParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean supports(String billerCode) {
        return "TOPUPNET".equalsIgnoreCase(billerCode);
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
                    objectMapper, billerCode, fileName, settlementDate, content, isComplete, "records", "transactions");
        }
        return SettlementParsingSupport.parseCsv(billerCode, fileName, settlementDate, content, isComplete);
    }
}
