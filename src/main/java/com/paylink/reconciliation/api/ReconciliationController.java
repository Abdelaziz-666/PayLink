package com.paylink.reconciliation.api;

import com.paylink.reconciliation.api.dto.ReconcileFileRequest;
import com.paylink.reconciliation.api.dto.ReconciliationItemResponse;
import com.paylink.reconciliation.api.dto.ReconciliationReportResponse;
import com.paylink.reconciliation.api.dto.ResolveDiscrepancyRequest;
import com.paylink.reconciliation.application.ReconciliationService;
import com.paylink.reconciliation.application.ReconciliationService.ReconcileSettlementCommand;
import com.paylink.reconciliation.application.ReconciliationService.ReconciliationReportDetails;
import com.paylink.reconciliation.domain.exception.InvalidSettlementFileException;
import com.paylink.shared.domain.event.DomainEvent.ReconciliationRequestedEvent;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reconciliation")
@Tag(name = "Reconciliation", description = "Daily biller settlement reconciliation and discrepancy reporting")
public class ReconciliationController {

    private final ReconciliationService reconciliationService;
    private ApplicationEventPublisher eventPublisher;

    public ReconciliationController(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @Autowired(required = false)
    public void setEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @PostMapping("/files/async")
    @Operation(summary = "Queue a biller settlement file for asynchronous event-driven reconciliation via RabbitMQ")
    public ResponseEntity<Map<String, String>> queueReconciliation(
            @Valid @RequestBody ReconcileFileRequest request
    ) {
        if (eventPublisher != null) {
            eventPublisher.publishEvent(new ReconciliationRequestedEvent(
                    request.billerId(),
                    request.billerCode(),
                    request.fileName(),
                    request.settlementDate(),
                    request.isComplete(),
                    request.content(),
                    request.adminUserId(),
                    Instant.now()
            ));
        }
        return ResponseEntity.accepted().body(Map.of(
                "status", "ACCEPTED",
                "fileName", request.fileName(),
                "settlementDate", request.settlementDate().toString(),
                "mode", "EVENT_DRIVEN"
        ));
    }

    @PostMapping("/files")
    @Operation(summary = "Reconcile a biller daily settlement file payload")
    public ResponseEntity<ReconciliationReportResponse> reconcilePayload(
            @Valid @RequestBody ReconcileFileRequest request
    ) {
        ReconciliationReportDetails details = reconciliationService.reconcile(new ReconcileSettlementCommand(
                request.billerId(),
                request.billerCode(),
                request.fileName(),
                request.settlementDate(),
                request.isComplete(),
                request.content(),
                request.adminUserId()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(ReconciliationReportResponse.from(details));
    }

    @PostMapping(value = "/files/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload and reconcile a biller daily settlement file (CSV, JSON, or XML)")
    public ResponseEntity<ReconciliationReportResponse> uploadAndReconcile(
            @RequestParam(required = false) UUID billerId,
            @RequestParam(required = false) String billerCode,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate settlementDate,
            @RequestParam(defaultValue = "true") boolean complete,
            @RequestParam(required = false) UUID adminUserId,
            @RequestParam("file") MultipartFile file
    ) {
        if (file == null || file.isEmpty()) {
            throw new InvalidSettlementFileException("Uploaded settlement file must not be empty");
        }
        String fileName = file.getOriginalFilename() != null && !file.getOriginalFilename().isBlank()
                ? file.getOriginalFilename()
                : "settlement-" + settlementDate + "-" + UUID.randomUUID() + ".csv";
        String content;
        try {
            content = new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new InvalidSettlementFileException("Could not read uploaded settlement file", ex);
        }

        ReconciliationReportDetails details = reconciliationService.reconcile(new ReconcileSettlementCommand(
                billerId,
                billerCode,
                fileName,
                settlementDate,
                complete,
                content,
                adminUserId
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(ReconciliationReportResponse.from(details));
    }

    @GetMapping("/reports")
    @Operation(summary = "List daily reconciliation reports with optional biller and date filters")
    public ResponseEntity<List<ReconciliationReportResponse>> listReports(
            @RequestParam(required = false) UUID billerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate settlementDate
    ) {
        List<ReconciliationReportResponse> reports = reconciliationService.listReports(billerId, settlementDate)
                .stream()
                .map(report -> ReconciliationReportResponse.from(report, List.of()))
                .toList();
        return ResponseEntity.ok(reports);
    }

    @GetMapping("/reports/{reportId}")
    @Operation(summary = "Get a reconciliation report including all discrepancy items")
    public ResponseEntity<ReconciliationReportResponse> getReport(@PathVariable UUID reportId) {
        return ResponseEntity.ok(ReconciliationReportResponse.from(reconciliationService.getReport(reportId)));
    }

    @PostMapping("/items/{itemId}/resolve")
    @Operation(summary = "Resolve a pending/mismatched reconciliation discrepancy item after support review")
    public ResponseEntity<ReconciliationItemResponse> resolveItem(
            @PathVariable UUID itemId,
            @Valid @RequestBody ResolveDiscrepancyRequest request
    ) {
        return ResponseEntity.ok(ReconciliationItemResponse.from(
                reconciliationService.resolveDiscrepancyItem(
                        itemId,
                        request.reviewerUserId(),
                        request.resolutionNote()
                )
        ));
    }
}
