package com.paylink.unit.reconciliation;

import com.paylink.reconciliation.domain.enums.DiscrepancyType;
import com.paylink.reconciliation.domain.enums.ReconciliationItemStatus;
import com.paylink.reconciliation.domain.enums.ReconciliationReportStatus;
import com.paylink.reconciliation.domain.model.ParsedSettlementFile;
import com.paylink.reconciliation.domain.model.ReconciliationDomainModels.ComparisonResult;
import com.paylink.reconciliation.domain.model.ReconciliationDomainModels.UnknownResolutionAction.ResolutionOutcome;
import com.paylink.reconciliation.domain.model.SettlementRecord;
import com.paylink.reconciliation.domain.service.SettlementComparisonService;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.PaymentReconciliationPort.PaymentSnapshot;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettlementComparisonServiceTest {

    private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");
    private static final LocalDate DATE = LocalDate.of(2026, 12, 15);
    private static final Instant START = DATE.atStartOfDay(CAIRO).toInstant();
    private static final Instant END = DATE.plusDays(1).atStartOfDay(CAIRO).toInstant();
    private static final Instant IN_WINDOW = START.plusSeconds(3600);

    private final SettlementComparisonService service = new SettlementComparisonService();

    @Test
    void matchingCompletedPaymentsProducesBalancedReport() {
        PaymentSnapshot p1 = snapshot("PAY-1", "TX-1", PaymentStatus.COMPLETED, "100.00", IN_WINDOW);
        PaymentSnapshot p2 = snapshot("PAY-2", "TX-2", PaymentStatus.COMPLETED, "250.50", IN_WINDOW);

        ParsedSettlementFile file = new ParsedSettlementFile(
                "NETCO",
                "NETCO_2026-12-15.csv",
                DATE,
                true,
                List.of(
                        new SettlementRecord("PAY-1", "TX-1", Money.ofEgp("100.00"), "SETTLED"),
                        new SettlementRecord("TX-2", null, Money.ofEgp("250.50"), "SETTLED")
                ),
                null
        );

        ComparisonResult result = service.compare(file, List.of(p1, p2), START, END, Instant.now());

        assertEquals(ReconciliationReportStatus.BALANCED, result.reportStatus());
        assertEquals(2, result.matchedCount());
        assertEquals(0, result.mismatchedCount());
        assertEquals(0, result.resolvedUnknownCount());
        assertEquals(Money.ofEgp("350.50"), result.fileTotalAmount());
        assertEquals(Money.ofEgp("350.50"), result.paylinkTotalAmount());
        assertTrue(result.items().isEmpty());
        assertTrue(result.unknownResolutions().isEmpty());
    }

    @Test
    void resolvesUnknownPresentToCompletedAndUnknownMissingFromCompleteFileToFailed() {
        PaymentSnapshot unknownPresent = snapshot("PAY-UNK-1", null, PaymentStatus.UNKNOWN, "120.00", IN_WINDOW);
        PaymentSnapshot unknownMissing = snapshot("PAY-UNK-2", null, PaymentStatus.UNKNOWN, "80.00", IN_WINDOW);

        ParsedSettlementFile file = new ParsedSettlementFile(
                "ELECTROCO",
                "ELECTROCO_2026-12-15.json",
                DATE,
                true,
                List.of(new SettlementRecord("PAY-UNK-1", "EL-999", Money.ofEgp("120.00"), "SETTLED")),
                null
        );

        ComparisonResult result = service.compare(file, List.of(unknownPresent, unknownMissing), START, END, Instant.now());

        assertEquals(ReconciliationReportStatus.BALANCED, result.reportStatus());
        assertEquals(2, result.resolvedUnknownCount());
        assertEquals(0, result.mismatchedCount());
        assertEquals(2, result.unknownResolutions().size());
        assertEquals(ResolutionOutcome.COMPLETE, result.unknownResolutions().get(0).outcome());
        assertEquals("EL-999", result.unknownResolutions().get(0).billerTxRef());
        assertEquals(ResolutionOutcome.FAIL_AND_RELEASE, result.unknownResolutions().get(1).outcome());
        assertTrue(result.items().stream().allMatch(i -> i.status() == ReconciliationItemStatus.RESOLVED));
    }

    @Test
    void incompleteSettlementFileDoesNotFinalizeUnknownPayments() {
        PaymentSnapshot unknownMissing = snapshot("PAY-UNK-3", null, PaymentStatus.UNKNOWN, "90.00", IN_WINDOW);

        ParsedSettlementFile file = new ParsedSettlementFile(
                "NETCO",
                "NETCO_PARTIAL.csv",
                DATE,
                false,
                List.of(),
                Money.zero()
        );

        ComparisonResult result = service.compare(file, List.of(unknownMissing), START, END, Instant.now());

        assertEquals(ReconciliationReportStatus.DISCREPANCY_FOUND, result.reportStatus());
        assertEquals(0, result.resolvedUnknownCount());
        assertEquals(1, result.mismatchedCount());
        assertTrue(result.unknownResolutions().isEmpty());
        assertEquals(DiscrepancyType.MISSING_IN_BILLER, result.items().get(0).discrepancyType());
        assertEquals(ReconciliationItemStatus.PENDING_REVIEW, result.items().get(0).status());
    }

    @Test
    void flagsFailedOrRefundedInSettlementAndOtherDiscrepancies() {
        PaymentSnapshot refunded = snapshot("PAY-FAIL-1", null, PaymentStatus.REFUNDED, "150.00", IN_WINDOW);
        PaymentSnapshot missingInBiller = snapshot("PAY-MISS-1", null, PaymentStatus.COMPLETED, "200.00", IN_WINDOW);
        PaymentSnapshot amountMismatch = snapshot("PAY-AMT-1", null, PaymentStatus.COMPLETED, "300.00", IN_WINDOW);

        ParsedSettlementFile file = new ParsedSettlementFile(
                "TOPUPNET",
                "TOPUPNET_2026-12-15.json",
                DATE,
                true,
                List.of(
                        new SettlementRecord("PAY-FAIL-1", "TP-1", Money.ofEgp("150.00"), "SETTLED"),
                        new SettlementRecord("PAY-AMT-1", "TP-2", Money.ofEgp("295.00"), "SETTLED"),
                        new SettlementRecord("PAY-GHOST-1", "TP-3", Money.ofEgp("50.00"), "SETTLED")
                ),
                null
        );

        ComparisonResult result = service.compare(
                file,
                List.of(refunded, missingInBiller, amountMismatch),
                START,
                END,
                Instant.now()
        );

        assertEquals(ReconciliationReportStatus.DISCREPANCY_FOUND, result.reportStatus());
        assertEquals(4, result.mismatchedCount());
        assertTrue(result.unknownResolutions().isEmpty());
        assertTrue(result.items().stream().anyMatch(i ->
                i.externalReference().equals("PAY-FAIL-1")
                        && i.discrepancyType() == DiscrepancyType.STATUS_MISMATCH
                        && i.status() == ReconciliationItemStatus.PENDING_REVIEW));
        assertTrue(result.items().stream().anyMatch(i ->
                i.externalReference().equals("PAY-AMT-1")
                        && i.discrepancyType() == DiscrepancyType.AMOUNT_MISMATCH));
        assertTrue(result.items().stream().anyMatch(i ->
                i.externalReference().equals("PAY-GHOST-1")
                        && i.discrepancyType() == DiscrepancyType.MISSING_IN_PAYLINK));
        assertTrue(result.items().stream().anyMatch(i ->
                i.externalReference().equals("PAY-MISS-1")
                        && i.discrepancyType() == DiscrepancyType.MISSING_IN_BILLER));
    }

    private PaymentSnapshot snapshot(
            String ref,
            String billerTxRef,
            PaymentStatus status,
            String principal,
            Instant occurredAt
    ) {
        Money p = Money.ofEgp(principal);
        Money fee = Money.ofEgp("2.50");
        return new PaymentSnapshot(
                UUID.randomUUID(),
                ref,
                billerTxRef,
                UUID.randomUUID(),
                null,
                status,
                p,
                fee,
                Money.zero(),
                p.add(fee),
                occurredAt
        );
    }
}
