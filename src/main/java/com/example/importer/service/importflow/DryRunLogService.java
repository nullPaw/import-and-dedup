package com.example.importer.service.importflow;

import java.nio.file.Files;
import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Handles DRY_RUN behavior and log creation.
 */
@Service
public class DryRunLogService {
    private static final Logger logger = LoggerFactory.getLogger(DryRunLogService.class);
    private static final String DRY_RUN_LOG = "dry_run_log.txt";
    private static final String DRY_RUN_LOG_FROM_MAPS = "dry_run_log_from_maps.txt";
    private static final String DRY_RUN_MSG = "DRY_RUN: no records imported\n";
    private static final String DRY_RUN_FROM_MAPS_MSG = "DRY_RUN: no records imported from maps\n";
    private static final String REPORTS_DIR = "reports";
    private static final String IMPORT_REPORTS_DIR = "importReports";

    public boolean shouldShortCircuit(boolean dryRunEnabled, boolean dupCheck) {
        if (!dryRunEnabled) {
            return false;
        }
        // In dry-run we still want to allow duplicate checking and report generation
        // so we do not return immediately here when dupCheck is requested.
        return !dupCheck;
    }

    public String getDryRunLogName() {
        return DRY_RUN_LOG;
    }

    public Path createDryRunLog() throws Exception {
        return createDryRunLog(DRY_RUN_LOG, DRY_RUN_MSG);
    }

    public Path createDryRunLogFromMaps() throws Exception {
        return createDryRunLog(DRY_RUN_LOG_FROM_MAPS, DRY_RUN_FROM_MAPS_MSG);
    }

    private Path createDryRunLog(String filename, String message) throws Exception {
        Path logFile = java.nio.file.Paths.get(REPORTS_DIR, IMPORT_REPORTS_DIR, filename);
        if (!Files.exists(logFile.getParent())) {
            Files.createDirectories(logFile.getParent());
        }
        Files.writeString(logFile, message);
        logger.info("DRY RUN: log created at {}", logFile.toAbsolutePath());
        return logFile;
    }
}
