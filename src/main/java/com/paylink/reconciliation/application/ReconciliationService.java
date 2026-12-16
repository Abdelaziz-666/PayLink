package com.paylink.reconciliation.application;

import com.paylink.reconciliation.application.BillerCatalogReader.BillerInfo;
import com.paylink.reconciliation.domain.model.ParsedSettlementFile;
import com.paylink.reconciliation.domain.model.ReconciliationDomainModels.ComparisonResult;
import com.paylink.reconciliation.domain.model.ReconciliationDomainModels.DiscrepancyItemDraft;
import com.paylink.reconciliation.domain.model.ReconciliationDomainModels.UnknownResolutionAction;
import com.paylink.reconciliation.domain.model.ReconciliationDomainModels.UnknownResolutionAction.ResolutionOutcome;
import com.paylink.reconciliation.domain.model.SettlementRecord;
import com.paylink.reconciliation.domain.service.SettlementComparisonService;
import com.paylink.reconciliation.infrastructure.parser.SettlementParserFactory;
import com.paylink.reconciliation.infrastructure.persistence.ReconciliationItemEntity;
import com.paylink.reconciliation.infrastructure.persistence.ReconciliationItemJpaRepository;
import com.paylink.reconciliation.infrastructure.persistence.ReconciliationReportEntity;
import com.paylink.reconciliation.infrastructure.persistence.ReconciliationReportJpaRepository;
import com.paylink.reconciliation.infrastructure.persistence.SettlementFileEntity;
import com.paylink.reconciliation.infrastructure.persistence.SettlementFileJpaRepository;
import com.paylink.shared.domain.event.DomainEvent.ReconciliationCompletedEvent;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.AuditLogPort.AuditCommand;
import com.paylink.shared.ports.PaymentReconciliationPort;
import com.paylink.shared.ports.PaymentReconciliationPort.PaymentSnapshot;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
public class ReconciliationService {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Africa/Cairo");

    private final BillerCatalogReader billerCatalogReader;
    private final SettlementParserFactory parserFactory;
    private final SettlementFileJpaRepository settlementFileRepository;
    private final ReconciliationReportJpaRepository reportRepository;
    private final ReconciliationItemJpaRepository itemRepository;
    private final PaymentReconciliationPort paymentReconciliationPort;
    private final ObjectProvider<AuditLogPort> auditLogPortProvider;
    private final SettlementComparisonService comparisonService = new SettlementComparisonService();
    private ApplicationEventPublisher eventPublisher;

    public ReconciliationService(
            BillerCatalogReader billerCatalogReader,
            SettlementParserFactory parserFactory,
            SettlementFileJpaRepository settlementFileRepository,
            ReconciliationReportJpaRepository reportRepository,
            ReconciliationItemJpaRepository itemRepository,
            PaymentReconciliationPort paymentReconciliationPort,
            ObjectProvider<AuditLogPort> auditLogPortProvider
    ) {
        this.billerCatalogReader = billerCatalogReader;
        this.parserFactory = parserFactory;
        this.settlementFileRepository = settlementFileRepository;
        this.reportRepository = reportRepository;
        this.itemRepository = itemRepository;
        this.paymentReconciliationPort = paymentReconciliationPort;
        this.auditLogPortProvider = auditLogPortProvider;
    }

    @Autowired(required = false)
    public void setEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public ReconciliationReportDetails reconcile(ReconcileSettlementCommand command) {
        Objects.requireNonNull(command, "command is required");
        if (command.fileName() == null || command.fileName().isBlank()) {
            throw new IllegalArgumentException("fileName is required");
        }
        Objects.requireNonNull(command.settlementDate(), "settlementDate is required");

        BillerInfo biller = resolveBiller(command.billerId(), command.billerCode());
        String normalizedFileName = command.fileName().trim();
        if (settlementFileRepository.existsByFileName(normalizedFileName)) {
            throw new IllegalStateException("Settlement file already reconciled: " + normalizedFileName);
        }

        ParsedSettlementFile parsedFile = parserFactory.parse(
                biller.billerCode(),
                normalizedFileName,
                command.settlementDate(),
                command.content(),
                command.complete()
        );

        Instant windowStart = command.settlementDate().atStartOfDay(DEFAULT_ZONE).toInstant();
        Instant windowEnd = command.settlementDate().plusDays(1).atStartOfDay(DEFAULT_ZONE).toInstant();

        Set<String> externalRefs = new LinkedHashSet<>();
        for (SettlementRecord record : parsedFile.records()) {
            externalRefs.add(record.externalReference());
            if (record.billerTxRef() != null) {
                externalRefs.add(record.billerTxRef());
            }
        }

        List<PaymentSnapshot> paylinkPayments = paymentReconciliationPort.findPaymentsForReconciliation(
                biller.billerId(),
                windowStart,
                windowEnd,
                externalRefs
        );

        Instant now = Instant.now();
        ComparisonResult comparison = comparisonService.compare(
                parsedFile,
                paylinkPayments,
                windowStart,
                windowEnd,
                now
        );

        UUID fileId = UUID.randomUUID();
        SettlementFileEntity fileEntity = settlementFileRepository.save(new SettlementFileEntity(
                fileId,
                biller.billerId(),
                normalizedFileName,
                command.settlementDate(),
                comparison.fileRecordCount(),
                comparison.fileTotalAmount().amount(),
                parsedFile.complete(),
                now
        ));

        UUID reportId = UUID.randomUUID();
        ReconciliationReportEntity reportEntity = reportRepository.save(new ReconciliationReportEntity(
                reportId,
                fileEntity.getFileId(),
                biller.billerId(),
                command.adminUserId(),
                command.settlementDate(),
                comparison.fileRecordCount(),
                comparison.fileTotalAmount().amount(),
                comparison.paylinkRecordCount(),
                comparison.paylinkTotalAmount().amount(),
                comparison.matchedCount(),
                comparison.mismatchedCount(),
                comparison.resolvedUnknownCount(),
                comparison.reportStatus(),
                now
        ));

        List<ReconciliationItemEntity> itemEntities = comparison.items().stream()
                .map(draft -> toItemEntity(reportId, draft))
                .toList();
        if (!itemEntities.isEmpty()) {
            itemRepository.saveAll(itemEntities);
        }

        for (UnknownResolutionAction action : comparison.unknownResolutions()) {
            if (action.outcome() == ResolutionOutcome.COMPLETE) {
                paymentReconciliationPort.resolveUnknownToCompleted(
                        action.paymentId(),
                        action.billerTxRef(),
                        action.reason(),
                        now
                );
            } else {
                paymentReconciliationPort.resolveUnknownToFailedAndReleaseHold(
                        action.paymentId(),
                        action.reason(),
                        now
                );
            }
        }

        recordAudit(
                command.adminUserId(),
                "RECONCILIATION_COMPLETED",
                "RECONCILIATION_REPORT",
                reportId,
                null,
                Map.of(
                        "billerCode", biller.billerCode(),
                        "fileName", normalizedFileName,
                        "status", comparison.reportStatus().name(),
                        "matchedCount", comparison.matchedCount(),
                        "mismatchedCount", comparison.mismatchedCount(),
                        "resolvedUnknownCount", comparison.resolvedUnknownCount()
                ),
                "Daily settlement reconciliation executed for " + biller.billerCode() + " on " + command.settlementDate()
        );

        if (eventPublisher != null) {
            eventPublisher.publishEvent(new ReconciliationCompletedEvent(
                    reportId,
                    biller.billerId(),
                    biller.billerCode(),
                    command.settlementDate(),
                    comparison.reportStatus().name(),
                    comparison.matchedCount(),
                    comparison.mismatchedCount(),
                    comparison.resolvedUnknownCount(),
                    now
            ));
        }

        return new ReconciliationReportDetails(reportEntity, itemEntities);
    }

    @Transactional(readOnly = true)
    public ReconciliationReportDetails getReport(UUID reportId) {
        ReconciliationReportEntity report = reportRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("Reconciliation report not found: " + reportId));
        List<ReconciliationItemEntity> items = itemRepository.findByReportIdOrderByExternalReferenceAsc(reportId);
        return new ReconciliationReportDetails(report, items);
    }

    @Transactional(readOnly = true)
    public List<ReconciliationReportEntity> listReports(UUID billerId, LocalDate settlementDate) {
        if (billerId != null && settlementDate != null) {
            return reportRepository.findByBillerIdAndSettlementDateOrderByGeneratedAtDesc(billerId, settlementDate);
        }
        if (billerId != null) {
            return reportRepository.findByBillerIdOrderByGeneratedAtDesc(billerId);
        }
        if (settlementDate != null) {
            return reportRepository.findBySettlementDateOrderByGeneratedAtDesc(settlementDate);
        }
        return reportRepository.findAllByOrderByGeneratedAtDesc();
    }

    @Transactional
    public ReconciliationItemEntity resolveDiscrepancyItem(UUID itemId, UUID reviewerUserId, String resolutionNote) {
        Objects.requireNonNull(itemId, "itemId is required");
        if (resolutionNote == null || resolutionNote.isBlank()) {
            throw new IllegalArgumentException("resolutionNote is required");
        }
        ReconciliationItemEntity item = itemRepository.findById(itemId)
                .orElseThrow(() -> new IllegalArgumentException("Reconciliation item not found: " + itemId));

        String previousStatus = item.getStatus().name();
        Instant now = Instant.now();
        item.resolve(resolutionNote, now);
        itemRepository.save(item);

        ReconciliationReportEntity report = reportRepository.findById(item.getReportId())
                .orElseThrow(() -> new IllegalStateException("Parent report not found: " + item.getReportId()));
        report.markItemResolved();
        reportRepository.save(report);

        recordAudit(
                reviewerUserId,
                "RECONCILIATION_ITEM_RESOLVED",
                "RECONCILIATION_ITEM",
                item.getItemId(),
                Map.of("status", previousStatus),
                Map.of("status", item.getStatus().name(), "reportStatus", report.getStatus().name()),
                resolutionNote.trim()
        );

        return item;
    }

    private BillerInfo resolveBiller(UUID billerId, String billerCode) {
        if (billerId != null) {
            return billerCatalogReader.findById(billerId)
                    .orElseThrow(() -> new IllegalArgumentException("Biller not found: " + billerId));
        }
        if (billerCode != null && !billerCode.isBlank()) {
            return billerCatalogReader.findByCode(billerCode.trim())
                    .orElseThrow(() -> new IllegalArgumentException("Biller not found with code: " + billerCode));
        }
        throw new IllegalArgumentException("Either billerId or billerCode must be provided");
    }

    private ReconciliationItemEntity toItemEntity(UUID reportId, DiscrepancyItemDraft draft) {
        return new ReconciliationItemEntity(
                UUID.randomUUID(),
                reportId,
                draft.paymentId(),
                draft.externalReference(),
                draft.discrepancyType(),
                draft.fileAmount() != null ? draft.fileAmount().amount() : null,
                draft.systemAmount() != null ? draft.systemAmount().amount() : null,
                draft.status(),
                draft.differenceReason(),
                draft.resolvedAt()
        );
    }

    private void recordAudit(
            UUID actorUserId,
            String actionType,
            String entityType,
            UUID entityId,
            Map<String, Object> oldValue,
            Map<String, Object> newValue,
            String reason
    ) {
        AuditLogPort auditLogPort = auditLogPortProvider.getIfAvailable();
        if (auditLogPort != null) {
            auditLogPort.record(new AuditCommand(
                    actorUserId,
                    null,
                    actorUserId != null ? "USER" : "SYSTEM",
                    actionType,
                    entityType,
                    entityId,
                    null,
                    oldValue,
                    newValue,
                    reason
            ));
        }
    }

    public record ReconcileSettlementCommand(
            UUID billerId,
            String billerCode,
            String fileName,
            LocalDate settlementDate,
            boolean complete,
            String content,
            UUID adminUserId
    ) {}

    public record ReconciliationReportDetails(
            ReconciliationReportEntity report,
            List<ReconciliationItemEntity> items
    ) {}
}