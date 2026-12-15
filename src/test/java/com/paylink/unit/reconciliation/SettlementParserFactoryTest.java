package com.paylink.unit.reconciliation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.reconciliation.domain.exception.InvalidSettlementFileException;
import com.paylink.reconciliation.domain.model.ParsedSettlementFile;
import com.paylink.reconciliation.infrastructure.parser.AquaCoXmlSettlementParser;
import com.paylink.reconciliation.infrastructure.parser.ElectroCoJsonSettlementParser;
import com.paylink.reconciliation.infrastructure.parser.NetCoCsvSettlementParser;
import com.paylink.reconciliation.infrastructure.parser.SettlementParserFactory;
import com.paylink.reconciliation.infrastructure.parser.TopUpNetJsonSettlementParser;
import com.paylink.shared.domain.vo.Money;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettlementParserFactoryTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 15);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final SettlementParserFactory factory = new SettlementParserFactory(
            List.of(
                    new NetCoCsvSettlementParser(),
                    new ElectroCoJsonSettlementParser(objectMapper),
                    new TopUpNetJsonSettlementParser(objectMapper),
                    new AquaCoXmlSettlementParser()
            ),
            objectMapper
    );

    @Test
    void parsesNetCoCsvWithTrailerAndDetectsIncompleteCount() {
        String csv = """
                payment_reference,biller_tx_ref,amount_egp,status
                PAY-1,NC-1,100.00,SETTLED
                PAY-2,NC-2,50.50,SETTLED
                TOTAL,2,150.50
                """;
        ParsedSettlementFile parsed = factory.parse("NETCO", "netco.csv", DATE, csv, true);
        assertTrue(parsed.complete());
        assertEquals(2, parsed.records().size());
        assertEquals(Money.ofEgp("150.50"), parsed.totalAmount());

        String incompleteCsv = """
                payment_reference,biller_tx_ref,amount_egp,status
                PAY-1,NC-1,100.00,SETTLED
                TOTAL,3,100.00
                """;
        ParsedSettlementFile partial = factory.parse("NETCO", "netco-partial.csv", DATE, incompleteCsv, true);
        assertFalse(partial.complete());
    }

    @Test
    void parsesElectroCoJsonAndTopUpNetJson() {
        String electroJson = """
                {
                  "recordCount": 1,
                  "totalAmountEgp": "220.00",
                  "transactions": [
                    { "paymentReference": "PAY-EL-1", "billerTxRef": "EL-1", "amountEgp": "220.00", "status": "SETTLED" }
                  ]
                }
                """;
        ParsedSettlementFile electro = factory.parse("ELECTROCO", "electro.json", DATE, electroJson, true);
        assertEquals(1, electro.records().size());
        assertEquals("PAY-EL-1", electro.records().get(0).externalReference());

        String topUpJson = """
                {
                  "records": [
                    { "reference": "PAY-TP-1", "txRef": "TP-9", "amount": "75.00" }
                  ]
                }
                """;
        ParsedSettlementFile topUp = factory.parse("TOPUPNET", "topup.json", DATE, topUpJson, true);
        assertEquals(1, topUp.records().size());
        assertEquals(Money.ofEgp("75.00"), topUp.totalAmount());
    }

    @Test
    void parsesAquaCoXmlAndSupportsDynamicNewBiller() {
        String xml = """
                <SettlementBatch>
                    <Record>
                        <PaymentReference>PAY-AQ-1</PaymentReference>
                        <BillerTxRef>AQ-77</BillerTxRef>
                        <AmountEgp>65.00</AmountEgp>
                        <Status>SETTLED</Status>
                    </Record>
                </SettlementBatch>
                """;
        ParsedSettlementFile aqua = factory.parse("AQUACO", "aquaco.xml", DATE, xml, true);
        assertEquals(1, aqua.records().size());
        assertEquals("AQ-77", aqua.records().get(0).billerTxRef());

        String newBillerCsv = "PAY-NEW-1,NB-1,140.00";
        ParsedSettlementFile dynamic = factory.parse("GASCO", "gasco.csv", DATE, newBillerCsv, true);
        assertEquals(1, dynamic.records().size());
        assertEquals(Money.ofEgp("140.00"), dynamic.totalAmount());
    }

    @Test
    void rejectsMalformedSettlementContent() {
        assertThrows(InvalidSettlementFileException.class,
                () -> factory.parse("ELECTROCO", "bad.json", DATE, "{not-valid-json", true));
        assertThrows(InvalidSettlementFileException.class,
                () -> factory.parse("AQUACO", "bad.xml", DATE, "<SettlementBatch><Broken>", true));
        assertThrows(InvalidSettlementFileException.class,
                () -> factory.parse("NETCO", "empty.csv", DATE, "   ", true));
    }
}
