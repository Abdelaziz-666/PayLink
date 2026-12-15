package com.paylink.reconciliation.infrastructure.parser;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.reconciliation.domain.model.ParsedSettlementFile;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * Selects the biller-specific SettlementFileParser or falls back to format auto-detection
 * for newly onboarded billers (supporting extensibility without modifying reconciliation core).
 */
@Component
public class SettlementParserFactory {

    private final List<SettlementFileParser> parsers;
    private final ObjectMapper objectMapper;

    public SettlementParserFactory(List<SettlementFileParser> parsers, ObjectMapper objectMapper) {
        this.parsers = parsers != null ? parsers : List.of();
        this.objectMapper = objectMapper;
    }

    public ParsedSettlementFile parse(
            String billerCode,
            String fileName,
            LocalDate settlementDate,
            String content,
            boolean isComplete
    ) {
        for (SettlementFileParser parser : parsers) {
            if (parser.supports(billerCode)) {
                return parser.parse(billerCode, fileName, settlementDate, content, isComplete);
            }
        }
        String trimmed = content != null ? content.trim() : "";
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            return SettlementParsingSupport.parseJson(
                    objectMapper, billerCode, fileName, settlementDate, content, isComplete, "transactions", "records");
        }
        if (trimmed.startsWith("<")) {
            return SettlementParsingSupport.parseXml(billerCode, fileName, settlementDate, content, isComplete);
        }
        return SettlementParsingSupport.parseCsv(billerCode, fileName, settlementDate, content, isComplete);
    }
}
