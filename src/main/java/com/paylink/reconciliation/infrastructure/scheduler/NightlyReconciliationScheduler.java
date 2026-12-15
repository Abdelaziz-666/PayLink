package com.paylink.reconciliation.infrastructure.scheduler;

import com.paylink.reconciliation.application.ReconciliationService;
import com.paylink.reconciliation.application.ReconciliationService.ReconcileSettlementCommand;
import com.paylink.reconciliation.infrastructure.persistence.SettlementFileJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Nightly batch job that scans a configured settlement drop directory for files named
 * {@code <BILLER_CODE>_<YYYY-MM-DD>.<csv|json|xml>} and reconciles any unprocessed files.
 * Malformed or failing files are logged and skipped without blocking other billers (per A-18).
 */
@Component
public class NightlyReconciliationScheduler {

    private static final Logger log = LoggerFactory.getLogger(NightlyReconciliationScheduler.class);
    private static final Pattern FILE_NAME_PATTERN =
            Pattern.compile("^([A-Za-z0-9_-]+)[_-](\\d{4}-\\d{2}-\\d{2})\\.(csv|json|xml)$", Pattern.CASE_INSENSITIVE);

    private final ReconciliationService reconciliationService;
    private final SettlementFileJpaRepository settlementFileRepository;
    private final String inputDir;

    public NightlyReconciliationScheduler(
            ReconciliationService reconciliationService,
            SettlementFileJpaRepository settlementFileRepository,
            @Value("${paylink.reconciliation.input-dir:}") String inputDir
    ) {
        this.reconciliationService = reconciliationService;
        this.settlementFileRepository = settlementFileRepository;
        this.inputDir = inputDir;
    }

    @Scheduled(cron = "${paylink.reconciliation.cron:0 0 2 * * *}", zone = "Africa/Cairo")
    public int processPendingSettlementFiles() {
        if (inputDir == null || inputDir.isBlank()) {
            return 0;
        }
        Path dir = Path.of(inputDir);
        if (!Files.isDirectory(dir)) {
            return 0;
        }

        int processed = 0;
        try (Stream<Path> paths = Files.list(dir)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                String fileName = path.getFileName().toString();
                if (settlementFileRepository.existsByFileName(fileName)) {
                    continue;
                }
                Matcher matcher = FILE_NAME_PATTERN.matcher(fileName);
                if (!matcher.matches()) {
                    log.warn("Skipping unrecognized settlement filename: {}", fileName);
                    continue;
                }
                String billerCode = matcher.group(1);
                LocalDate settlementDate;
                try {
                    settlementDate = LocalDate.parse(matcher.group(2));
                } catch (DateTimeParseException ex) {
                    log.warn("Invalid settlement date in filename: {}", fileName);
                    continue;
                }
                try {
                    String content = Files.readString(path, StandardCharsets.UTF_8);
                    reconciliationService.reconcile(new ReconcileSettlementCommand(
                            null, billerCode, fileName, settlementDate, true, content, null
                    ));
                    processed++;
                } catch (RuntimeException | IOException ex) {
                    log.error("Failed to reconcile settlement file {}", fileName, ex);
                }
            }
        } catch (IOException ex) {
            log.error("Failed to scan settlement directory {}", dir, ex);
        }
        return processed;
    }
}
