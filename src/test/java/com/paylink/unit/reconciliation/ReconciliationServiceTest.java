package com.paylink.unit.reconciliation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.reconciliation.application.BillerCatalogReader;
import com.paylink.reconciliation.application.BillerCatalogReader.BillerInfo;
import com.paylink.reconciliation.application.ReconciliationService;
import com.paylink.reconciliation.application.ReconciliationService.ReconcileSettlementCommand;
import com.paylink.reconciliation.application.ReconciliationService.ReconciliationReportDetails;
import com.paylink.reconciliation.domain.enums.DiscrepancyType;
import com.paylink.reconciliation.domain.enums.ReconciliationItemStatus;
import com.paylink.reconciliation.domain.enums.ReconciliationReportStatus;
import com.paylink.reconciliation.infrastructure.parser.NetCoCsvSettlementParser;
import com.paylink.reconciliation.infrastructure.parser.SettlementParserFactory;
import com.paylink.reconciliation.infrastructure.persistence.ReconciliationItemEntity;
import com.paylink.reconciliation.infrastructure.persistence.ReconciliationItemJpaRepository;
import com.paylink.reconciliation.infrastructure.persistence.ReconciliationReportEntity;
import com.paylink.reconciliation.infrastructure.persistence.ReconciliationReportJpaRepository;
import com.paylink.reconciliation.infrastructure.persistence.SettlementFileEntity;
import com.paylink.reconciliation.infrastructure.persistence.SettlementFileJpaRepository;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.PaymentReconciliationPort;
import com.paylink.shared.ports.PaymentReconciliationPort.PaymentSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReconciliationServiceTest {

    private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");
    private static final LocalDate DATE = LocalDate.of(2026, 12, 15);
    private static final UUID BILLER_ID = UUID.fromString("11111111-1111-1111-1111-111111111104");

    private BillerCatalogReader billerCatalogReader;
    private SettlementFileJpaRepository settlementFileRepository;
    private ReconciliationReportJpaRepository reportRepository;
    private ReconciliationItemJpaRepository itemRepository;
    private PaymentReconciliationPort paymentReconciliationPort;
    private AuditLogPort auditLogPort;
    private ReconciliationService reconciliationService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        billerCatalogReader = mock(BillerCatalogReader.class);
        settlementFileRepository = mock(SettlementFileJpaRepository.class);
        reportRepository = mock(ReconciliationReportJpaRepository.class);
        itemRepository = mock(ReconciliationItemJpaRepository.class);
        paymentReconciliationPort = mock(PaymentReconciliationPort.class);
        auditLogPort = mock(AuditLogPort.class);

        ObjectProvider<AuditLogPort> auditProvider = new ObjectProvider<>() {
            @Override public AuditLogPort getObject() { return auditLogPort; }
            @Override public AuditLogPort getObject(Object... args) { return auditLogPort; }
            @Override public AuditLogPort getIfAvailable() { return auditLogPort; }
            @Override public AuditLogPort getIfUnique() { return auditLogPort; }
        };

        SettlementParserFactory parserFactory = new SettlementParserFactory(
                List.of(new NetCoCsvSettlementParser()),
                new ObjectMapper()
        );

        when(settlementFileRepository.save(any(SettlementFileEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(reportRepository.save(any(ReconciliationReportEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(itemRepository.saveAll(anyList()))
                .thenAnswer(inv -> inv.getArgument(0));

        reconciliationService = new ReconciliationService(
                billerCatalogReader,
                parserFactory,
                settlementFileRepository,
                reportRepository,
                itemRepository,
                paymentReconciliationPort,
                auditProvider
        );
    }

    @Test
    void reconcilesFileResolvesUnknownsAndFlagsFailedInSettlement() {
        when(billerCatalogReader.findByCode("NETCO"))
                .thenReturn(Optional.of(new BillerInfo(BILLER_ID, "NETCO", "NetCo")));
        when(settlementFileRepository.existsByFileName("NETCO_2026-12-15.csv")).thenReturn(false);

        Instant inWindow = DATE.atStartOfDay(CAIRO).toInstant().plusSeconds(7200);
        UUID failedId = UUID.randomUUID();
        UUID unkPresentId = UUID.randomUUID();
        UUID unkAbsentId = UUID.randomUUID();

        when(paymentReconciliationPort.findPaymentsForReconciliation(eq(BILLER_ID), any(), any(), any()))
                .thenReturn(List.of(
                        snapshot(failedId, "PAY-FAIL", PaymentStatus.FAILED, "100.00", inWindow),
                        snapshot(unkPresentId, "PAY-UNK-1", PaymentStatus.UNKNOWN, "150.00", inWindow),
                        snapshot(unkAbsentId, "PAY-UNK-2", PaymentStatus.UNKNOWN, "75.00", inWindow)
                ));

        String csv = """
                payment_reference,biller_tx_ref,amount_egp,status
                PAY-FAIL,NC-1,100.00,SETTLED
                PAY-UNK-1,NC-2,150.00,SETTLED
                """;

        ReconciliationReportDetails details = reconciliationService.reconcile(new ReconcileSettlementCommand(
                null, "NETCO", "NETCO_2026-12-15.csv", DATE, true, csv, null
        ));

        assertEquals(ReconciliationReportStatus.DISCREPANCY_FOUND, details.report().getStatus());
        assertEquals(1, details.report().getMismatchedCount());
        assertEquals(2, details.report().getResolvedUnknownCount());

        verify(paymentReconciliationPort).resolveUnknownToCompleted(eq(unkPresentId), eq("NC-2"), any(), any());
        verify(paymentReconciliationPort).resolveUnknownToFailedAndReleaseHold(eq(unkAbsentId), any(), any());
        verify(paymentReconciliationPort, never()).resolveUnknownToCompleted(eq(failedId), any(), any(), any());
        verify(auditLogPort).record(any());
    }

    @Test
    void rejectsDuplicateSettlementFileName() {
        when(billerCatalogReader.findByCode("NETCO"))
                .thenReturn(Optional.of(new BillerInfo(BILLER_ID, "NETCO", "NetCo")));
        when(settlementFileRepository.existsByFileName("NETCO_DUP.csv")).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> reconciliationService.reconcile(
                new ReconcileSettlementCommand(null, "NETCO", "NETCO_DUP.csv", DATE, true, "PAY-1,10.00", null)
        ));
    }

    @Test
    void resolvingPendingDiscrepancyItemUpdatesReportToBalanced() {
        UUID reportId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        ReconciliationItemEntity item = new ReconciliationItemEntity(
                itemId, reportId, UUID.randomUUID(), "PAY-FAIL",
                DiscrepancyType.STATUS_MISMATCH, new BigDecimal("100.00"), new BigDecimal("100.00"),
                ReconciliationItemStatus.PENDING_REVIEW, "Failed in PayLink", null
        );
        ReconciliationReportEntity report = new ReconciliationReportEntity(
                reportId, UUID.randomUUID(), BILLER_ID, null, DATE,
                1, new BigDecimal("100.00"), 0, BigDecimal.ZERO,
                0, 1, 0, ReconciliationReportStatus.DISCREPANCY_FOUND, Instant.now()
        );

        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));
        when(reportRepository.findById(reportId)).thenReturn(Optional.of(report));

        UUID reviewerId = UUID.randomUUID();
        ReconciliationItemEntity resolved = reconciliationService.resolveDiscrepancyItem(
                itemId, reviewerId, "Reversed by biller"
        );

        assertEquals(ReconciliationItemStatus.RESOLVED, resolved.getStatus());
        assertEquals(0, report.getMismatchedCount());
        assertEquals(ReconciliationReportStatus.BALANCED, report.getStatus());
        verify(auditLogPort).record(any());
    }

    private PaymentSnapshot snapshot(UUID id, String ref, PaymentStatus status, String amount, Instant occurredAt) {
        Money p = Money.ofEgp(amount);
        return new PaymentSnapshot(id, ref, null, UUID.randomUUID(), null, status, p, Money.zero(), Money.zero(), p, occurredAt);
    }
}
