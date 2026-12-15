package com.paylink.reconciliation.infrastructure.parser;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.reconciliation.domain.exception.InvalidSettlementFileException;
import com.paylink.reconciliation.domain.model.ParsedSettlementFile;
import com.paylink.reconciliation.domain.model.SettlementRecord;
import com.paylink.shared.domain.vo.Money;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Shared CSV, JSON, and XML settlement parsing primitives with strict validation.
 */
final class SettlementParsingSupport {

    private SettlementParsingSupport() {
    }

    static ParsedSettlementFile parseCsv(
            String billerCode,
            String fileName,
            LocalDate settlementDate,
            String content,
            boolean requestedComplete
    ) {
        String trimmed = requireNonBlank(content);
        String[] rawLines = trimmed.split("\\r?\\n");
        List<String> lines = new ArrayList<>();
        for (String line : rawLines) {
            if (!line.isBlank()) {
                lines.add(line.trim());
            }
        }
        if (lines.isEmpty()) {
            throw new InvalidSettlementFileException("Settlement CSV file is empty");
        }

        int startIdx = 0;
        Map<String, Integer> headerIndex = Map.of();
        String[] firstCols = splitCsvLine(lines.get(0));
        if (looksLikeHeader(firstCols)) {
            headerIndex = mapHeaders(firstCols);
            startIdx = 1;
        }

        List<SettlementRecord> records = new ArrayList<>();
        boolean complete = requestedComplete;
        Integer declaredCount = null;
        Money declaredTotal = null;

        for (int i = startIdx; i < lines.size(); i++) {
            String[] cols = splitCsvLine(lines.get(i));
            if (cols.length >= 2 && "TOTAL".equalsIgnoreCase(cols[0])) {
                try {
                    declaredCount = Integer.parseInt(cols[1]);
                    if (cols.length >= 3 && !cols[2].isBlank()) {
                        declaredTotal = parseNonNegativeMoney(cols[2], "CSV TOTAL trailer");
                    }
                } catch (NumberFormatException ex) {
                    throw new InvalidSettlementFileException("Malformed CSV TOTAL trailer: " + lines.get(i), ex);
                }
                continue;
            }

            if (headerIndex.isEmpty()) {
                if (cols.length < 2) {
                    throw new InvalidSettlementFileException("Malformed CSV row at line " + (i + 1) + ": " + lines.get(i));
                }
                String extRef = cols[0];
                String billerTxRef = cols.length >= 3 ? cols[1] : null;
                String amountRaw = cols.length >= 3 ? cols[2] : cols[1];
                String status = cols.length >= 4 ? cols[3] : "SETTLED";
                records.add(new SettlementRecord(extRef, billerTxRef, parsePositiveMoney(amountRaw, "line " + (i + 1)), status));
            } else {
                String extRef = colByNames(cols, headerIndex, "payment_reference", "external_reference", "reference", "tx_id");
                if (extRef == null || extRef.isBlank()) {
                    throw new InvalidSettlementFileException("Missing payment/external reference at CSV line " + (i + 1));
                }
                String billerTxRef = colByNames(cols, headerIndex, "biller_tx_ref", "tx_ref", "biller_reference");
                String amountRaw = colByNames(cols, headerIndex, "amount_egp", "amount", "principal_amount_egp");
                if (amountRaw == null || amountRaw.isBlank()) {
                    throw new InvalidSettlementFileException("Missing amount at CSV line " + (i + 1));
                }
                String status = colByNames(cols, headerIndex, "status", "settlement_status");
                records.add(new SettlementRecord(extRef, billerTxRef, parsePositiveMoney(amountRaw, "line " + (i + 1)), status));
            }
        }

        Money computedTotal = records.stream().map(SettlementRecord::amount).reduce(Money.zero(), Money::add);
        if (declaredCount != null && declaredCount != records.size()) {
            complete = false;
        }
        if (declaredTotal != null && declaredTotal.amount().compareTo(computedTotal.amount()) != 0) {
            throw new InvalidSettlementFileException(
                    "Settlement CSV trailer total " + declaredTotal.amount() + " does not match record sum " + computedTotal.amount());
        }

        return new ParsedSettlementFile(billerCode, fileName, settlementDate, complete, records, computedTotal);
    }

    static ParsedSettlementFile parseJson(
            ObjectMapper objectMapper,
            String billerCode,
            String fileName,
            LocalDate settlementDate,
            String content,
            boolean requestedComplete,
            String... containerKeys
    ) {
        String trimmed = requireNonBlank(content);
        JsonNode root;
        try {
            root = objectMapper.readTree(trimmed);
        } catch (JsonProcessingException ex) {
            throw new InvalidSettlementFileException("Malformed settlement JSON for biller " + billerCode, ex);
        }

        boolean complete = requestedComplete;
        Integer declaredCount = null;
        Money declaredTotal = null;
        JsonNode arrayNode = null;

        if (root.isArray()) {
            arrayNode = root;
        } else if (root.isObject()) {
            if (root.has("isComplete") && root.get("isComplete").isBoolean()) {
                complete = complete && root.get("isComplete").asBoolean();
            } else if (root.has("complete") && root.get("complete").isBoolean()) {
                complete = complete && root.get("complete").asBoolean();
            }
            if (root.has("recordCount") && root.get("recordCount").isInt()) {
                declaredCount = root.get("recordCount").asInt();
            }
            if (root.has("totalAmountEgp") && !root.get("totalAmountEgp").isNull()) {
                declaredTotal = parseNonNegativeMoney(root.get("totalAmountEgp").asText(), "JSON totalAmountEgp");
            }
            for (String key : containerKeys) {
                if (root.has(key)) {
                    arrayNode = root.get(key);
                    break;
                }
            }
            if (arrayNode == null) {
                for (String key : List.of("transactions", "records", "items", "entries")) {
                    if (root.has(key)) {
                        arrayNode = root.get(key);
                        break;
                    }
                }
            }
        }

        if (arrayNode == null || !arrayNode.isArray()) {
            throw new InvalidSettlementFileException("Settlement JSON must contain a records/transactions array");
        }

        List<SettlementRecord> records = new ArrayList<>();
        for (int i = 0; i < arrayNode.size(); i++) {
            JsonNode item = arrayNode.get(i);
            if (!item.isObject()) {
                throw new InvalidSettlementFileException("Malformed JSON entry at index " + i);
            }
            String extRef = firstJsonText(item, "paymentReference", "externalReference", "reference", "payment_reference");
            if (extRef == null || extRef.isBlank()) {
                throw new InvalidSettlementFileException("Missing external/payment reference at JSON index " + i);
            }
            String billerTxRef = firstJsonText(item, "billerTxRef", "txRef", "biller_tx_ref");
            String amountRaw = firstJsonText(item, "amountEgp", "amount", "amount_egp", "principalAmountEgp");
            if (amountRaw == null || amountRaw.isBlank()) {
                throw new InvalidSettlementFileException("Missing amount at JSON index " + i);
            }
            String status = firstJsonText(item, "status", "settlementStatus");
            records.add(new SettlementRecord(extRef, billerTxRef, parsePositiveMoney(amountRaw, "JSON index " + i), status));
        }

        Money computedTotal = records.stream().map(SettlementRecord::amount).reduce(Money.zero(), Money::add);
        if (declaredCount != null && declaredCount != records.size()) {
            complete = false;
        }
        if (declaredTotal != null && declaredTotal.amount().compareTo(computedTotal.amount()) != 0) {
            throw new InvalidSettlementFileException(
                    "Settlement JSON totalAmountEgp " + declaredTotal.amount() + " does not match record sum " + computedTotal.amount());
        }

        return new ParsedSettlementFile(billerCode, fileName, settlementDate, complete, records, computedTotal);
    }

    static ParsedSettlementFile parseXml(
            String billerCode,
            String fileName,
            LocalDate settlementDate,
            String content,
            boolean requestedComplete
    ) {
        String trimmed = requireNonBlank(content);
        Document doc;
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setExpandEntityReferences(false);
            factory.setNamespaceAware(true);
            doc = factory.newDocumentBuilder().parse(new InputSource(new StringReader(trimmed)));
        } catch (Exception ex) {
            throw new InvalidSettlementFileException("Malformed settlement XML for biller " + billerCode, ex);
        }

        NodeList recordNodes = doc.getElementsByTagNameNS("*", "Record");
        if (recordNodes.getLength() == 0) {
            recordNodes = doc.getElementsByTagName("Record");
        }
        if (recordNodes.getLength() == 0) {
            recordNodes = doc.getElementsByTagName("Transaction");
        }

        List<SettlementRecord> records = new ArrayList<>();
        for (int i = 0; i < recordNodes.getLength(); i++) {
            Node node = recordNodes.item(i);
            if (!(node instanceof Element el)) {
                continue;
            }
            String extRef = firstXmlText(el, "PaymentReference", "ExternalReference", "Reference");
            if (extRef == null || extRef.isBlank()) {
                throw new InvalidSettlementFileException("Missing PaymentReference/ExternalReference in XML record #" + (i + 1));
            }
            String billerTxRef = firstXmlText(el, "BillerTxRef", "TxRef");
            String amountRaw = firstXmlText(el, "AmountEgp", "Amount");
            if (amountRaw == null || amountRaw.isBlank()) {
                throw new InvalidSettlementFileException("Missing AmountEgp/Amount in XML record #" + (i + 1));
            }
            String status = firstXmlText(el, "Status", "SettlementStatus");
            records.add(new SettlementRecord(extRef, billerTxRef, parsePositiveMoney(amountRaw, "XML record #" + (i + 1)), status));
        }

        Money computedTotal = records.stream().map(SettlementRecord::amount).reduce(Money.zero(), Money::add);
        return new ParsedSettlementFile(billerCode, fileName, settlementDate, requestedComplete, records, computedTotal);
    }

    private static String requireNonBlank(String content) {
        if (content == null || content.isBlank()) {
            throw new InvalidSettlementFileException("Settlement file content must not be empty");
        }
        return content.trim();
    }

    private static String[] splitCsvLine(String line) {
        String[] raw = line.split(",", -1);
        for (int i = 0; i < raw.length; i++) {
            raw[i] = raw[i].trim();
        }
        return raw;
    }

    private static boolean looksLikeHeader(String[] cols) {
        if (cols.length == 0) {
            return false;
        }
        String first = cols[0].toLowerCase(Locale.ROOT);
        return first.contains("reference") || first.contains("tx_id") || first.equals("id");
    }

    private static Map<String, Integer> mapHeaders(String[] headers) {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < headers.length; i++) {
            map.put(headers[i].toLowerCase(Locale.ROOT), i);
        }
        return map;
    }

    private static String colByNames(String[] cols, Map<String, Integer> headers, String... names) {
        for (String name : names) {
            Integer idx = headers.get(name);
            if (idx != null && idx < cols.length) {
                return cols[idx];
            }
        }
        return null;
    }

    private static String firstJsonText(JsonNode node, String... fieldNames) {
        for (String name : fieldNames) {
            if (node.has(name) && !node.get(name).isNull()) {
                return node.get(name).asText();
            }
        }
        return null;
    }

    private static String firstXmlText(Element el, String... tagNames) {
        for (String tag : tagNames) {
            NodeList list = el.getElementsByTagNameNS("*", tag);
            if (list.getLength() == 0) {
                list = el.getElementsByTagName(tag);
            }
            if (list.getLength() > 0) {
                return list.item(0).getTextContent().trim();
            }
        }
        return null;
    }

    private static Money parsePositiveMoney(String raw, String context) {
        Money money = parseNonNegativeMoney(raw, context);
        if (!money.isPositive()) {
            throw new InvalidSettlementFileException("Settlement amount must be positive at " + context);
        }
        return money;
    }

    private static Money parseNonNegativeMoney(String raw, String context) {
        try {
            BigDecimal bd = new BigDecimal(raw.trim());
            if (bd.signum() < 0) {
                throw new InvalidSettlementFileException("Negative amount at " + context + ": " + raw);
            }
            return Money.ofEgp(bd);
        } catch (NumberFormatException ex) {
            throw new InvalidSettlementFileException("Invalid amount at " + context + ": " + raw, ex);
        }
    }
}
