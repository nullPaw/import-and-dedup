package com.example.importer.service.importflow;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.example.importer.exception.DuplicateCheckException;
import com.example.importer.exception.ExcelParsingException;
import com.example.importer.exception.ImportFailedException;
import com.example.importer.exception.MappingNotFoundException;
import com.example.importer.model.DeletionResult;
import com.example.importer.model.ImportResult;
import com.example.importer.service.duplicate.DuplicateReportService;
import com.example.importer.service.excel.ExcelMetadataImporter;
import com.example.importer.service.http.RestClient;
import com.example.importer.service.logging.ValidationLogWriter;
import com.example.importer.service.mapping.MetadataMappingService;

/**
 * Service orchestrating the metadata import workflow.
 * 
 * This service coordinates loading mappings, parsing Excel files,
 * importing records via REST, and optionally performing duplicate checks.
 * It provides centralized error handling, validation, and summary reporting.
 * 
 */
@Service
public class ImportService {
    // DRY RUN mode: set to true to simulate import without calling REST API
    private static final boolean DRY_RUN = false; // true uguale dry, false per la versione reale
    /**
     * Verifica le credenziali MyCoRe tramite RestClient.
     * Lancia ImportFailedException su errore di autenticazione.
     * @param username HTTP Basic Auth username
     * @param password HTTP Basic Auth password
     * @return true se autenticazione riuscita
     * @throws ImportFailedException se autenticazione fallita
     */
    public boolean verifyLogin(String username, String password) {
        return restClient.verifyLogin(username, password);
    }

    private static final Logger logger = LoggerFactory.getLogger(ImportService.class);

    private final MetadataMappingService mappingService;
    private final ExcelMetadataImporter excelImporter;
    private final RestClient restClient;
    private final DuplicateReportService duplicateReportService;
    private final ValidationLogWriter validationLogWriter;
    private final ImportReportService importReportService;

    /**
     * Constructs an ImportService with the required dependencies.
     *
     * @param mappingService    service for loading metadata mappings
     * @param excelImporter    service for parsing Excel files
     * @param restClient       service for importing records via REST
     * @param duplicateReportService service for duplicate detection and report generation
     * @param validationLogWriter service for writing validation logs
     * @param excelReportExporter service for generating Excel reports
     */
    public ImportService(MetadataMappingService mappingService,
                         ExcelMetadataImporter excelImporter,
                         RestClient restClient,
                         DuplicateReportService duplicateReportService,
                         ValidationLogWriter validationLogWriter,
                         ImportReportService importReportService) {
        this.mappingService = mappingService;
        this.excelImporter = excelImporter;
        this.restClient = restClient;
        this.duplicateReportService = duplicateReportService;
        this.validationLogWriter = validationLogWriter;
        this.importReportService = importReportService;
    }

    /**
     * Checks whether a mapping file exists for the given publication type.
     *
     * @param pubType the publication type key (e.g. "bachelor_thesis")
     * @return true if the mapping exists, false otherwise
     */
    public boolean mappingExists(String pubType) {
        return mappingService.mappingExists(pubType);
    }

    /**
     * Orchestrates the import of metadata with centralized error handling,
     * validation, detailed logging, and summary reporting.
     *
     * @param pubType    publication type (must correspond to a mappings/*.yaml)
     * @param excelPath  filesystem path to the Excel file
     * @param dupCheck   if true, perform duplicate detection after import
     * @param username   MyCoRe HTTP Basic Auth username
     * @param password   MyCoRe HTTP Basic Auth password
     * @return an ImportResult holding paths to the import log and optional duplicate report
     */
    public ImportResult importMetadata(
            String pubType,
            String excelPath,
            boolean dupCheck,
            String username,
            String password) {

        List<String> errorMessages = new ArrayList<>();
        Path logFile = null;
        Path dupFile = null;
        Path excelReportFile = null;

        if (DRY_RUN) {
            logger.info("DRY RUN: would import metadata for publication type '{}' from file '{}' with {}/***", pubType, excelPath, username);
            // In dry-run we still want to allow duplicate checking and report generation
            // so we do not return immediately here when dupCheck is requested.
            if (!dupCheck) {
                // Simula la creazione di un log temporaneo fittizio
                return new ImportResult("dry_run_log.txt", null, null);
            }
            // otherwise continue into the flow to parse and run duplicate check (no REST import will be executed)
        }

    try {
            // Validate mapping existence
            if (!mappingService.mappingExists(pubType)) {
                String msg = "Mapping file not found for publication type: " + pubType;
                logger.error(msg);
                errorMessages.add(msg);
                throw new MappingNotFoundException(msg);
            }

            // 1) Load mapping configuration
            List<Map<String, String>> mappings = mappingService.loadMapping(pubType);

            // 2) Parse Excel into a list of metadata records
            List<Map<String, String>> records = excelImporter.parseExcelFile(excelPath, mappings);

            applyNormalizedPubType(records, pubType);

            // Validate records against mapping rules (required fields and validators)
            ExcelMetadataImporter.ValidationResult validation = excelImporter.validateRecords(records, mappings);

            // Write skipped (invalid) records to a preliminary log file
            Path preliminaryLog = validationLogWriter.writePreliminaryValidationLog(validation);

            // 3) Import only valid records via REST to MyCoRe (skip actual REST calls in DRY_RUN)
            List<Map<String, String>> toImport = validation.validRecords;
            if (!DRY_RUN) {
                // restClient.importRecords will create its own log; we'll later merge with preliminaryLog
                logFile = restClient.importRecords(toImport, username, password);
            } else {
                // Create a fake log file to allow downstream report enrichment logic to run
                logFile = createDryRunLog("dry_run_log.txt", "DRY_RUN: no records imported\n");
            }

            // If we have a preliminaryLog (skipped records), merge it into the main log file so generateImportReport sees both successes and skipped info
            validationLogWriter.appendPreliminaryLog(preliminaryLog, logFile);

            // 5) Generate Excel report with imported metadata and URLs
            try {
                excelReportFile = importReportService.generateImportReport(records, logFile, pubType);
            } catch (Exception e) {
                String msg = "Failed to generate Excel import report: " + e.getMessage();
                logger.warn(msg, e);
                errorMessages.add(msg);
            }

            // 4) Optionally perform duplicate check and generate report
            if (dupCheck) {
                try {
                    DuplicateReportService.ReportResult reportResult =
                        duplicateReportService.generateReports(records, pubType);
                    dupFile = reportResult.duplicatePath();
                    if (reportResult.nonDuplicatePath() != null) {
                        // We choose to not change the ImportResult signature here; the duplicate path remains returned as before.
                        // If desired, we could extend ImportResult to carry the non-duplicate path as well.
                        logger.info("Non-duplicate report written to {}", reportResult.nonDuplicatePath().toAbsolutePath());
                    }

                } catch (DuplicateCheckException e) {
                    String msg = "Duplicate check failed: " + e.getMessage() + " [during duplicate check]";
                    logger.error(msg, e);
                    errorMessages.add(msg);
                } catch (UnsupportedOperationException e) {
                    String msg = "Duplicate report generation not implemented.";
                    logger.warn(msg);
                    errorMessages.add(msg);
                } catch (Exception e) {
                    String msg = "Unexpected error during duplicate check: " + e.getMessage();
                    logger.error(msg, e);
                    errorMessages.add(msg);
                }
            }

    } catch (MappingNotFoundException | ExcelParsingException e) {
        String msg = "Import failed: " + e.getMessage() + " [during importMetadata]";
        logger.error(msg, e);
        errorMessages.add(msg);
    } catch (ImportFailedException e) {
        // Se è errore autenticazione, rilancia subito e NON restituire ImportResult
        String msg = e.getMessage();
        if (msg != null && msg.contains("CLIENT ERROR") && (msg.contains("401") || msg.contains("403"))) {
            throw e;
        }
        // Altri errori: logga e aggiungi a errorMessages
        msg = "Import failed: " + msg + " [during importMetadata]";
        logger.error(msg, e);
        errorMessages.add(msg);
    } catch (Exception e) {
        String msg = "Unexpected error during import: " + e.getMessage() + " [during importMetadata]";
        logger.error(msg, e);
        errorMessages.add(msg);
    }

        // Controlla se tutti i record sono falliti (nessun SUCCESS nel log)
        boolean allFailed = isAllFailed(logFile);

        if (allFailed) {
            String msg = "IMPORT FAILED: tutti i record sono falliti (nessun oggetto creato con successo).";
            logger.error(msg);
            errorMessages.add(msg);
        }

        // Log summary of errors if any
        if (!errorMessages.isEmpty()) {
            logger.error("Import completed with errors:");
            for (String err : errorMessages) {
                logger.error(" - " + err);
            }
        } else {
            logger.info("Import completed successfully without errors.");
        }

        // Return result with log, duplicate report, and Excel report paths (may be null)
        return new ImportResult(
                logFile != null ? logFile.toString() : null,
                dupFile != null ? dupFile.toString() : null,
                excelReportFile != null ? excelReportFile.toString() : null
        );
    }

    private void applyNormalizedPubType(List<Map<String, String>> records, String pubType) {
        // Ensure publication type from the user selection is applied to all parsed records.
        if (pubType != null && !pubType.isBlank()) {
            com.example.importer.util.TypeNormalizationUtil typeNormalizer =
                new com.example.importer.util.TypeNormalizationUtil("type-normalization.yaml");
            String normalizedPubType = typeNormalizer.normalize(pubType);
            for (Map<String, String> rec : records) {
                // override user choice for publication type on all records
                rec.put("mods.type", normalizedPubType);
                rec.put("mods.genre", normalizedPubType);
            }
        }
    }

    private Path createDryRunLog(String filename, String message) throws Exception {
        Path logFile = java.nio.file.Paths.get("reports", "importReports", filename);
        if (!Files.exists(logFile.getParent())) {
            Files.createDirectories(logFile.getParent());
        }
        Files.writeString(logFile, message);
        return logFile;
    }

    private boolean isAllFailed(Path logFile) {
        if (logFile != null) {
            try {
                long successCount = Files.lines(logFile).filter(line -> line.startsWith("SUCCESS: ID=")).count();
                if (successCount == 0) {
                    return true;
                }
            } catch (Exception e) {
                logger.warn("Could not read import log to check for global failure: " + e.getMessage());
            }
        }
        return false;
    }

    /**
     * Import directly from a list of already-parsed records (maps of field->value).
     * This is used when the user chooses to import the non-duplicate records from a generated report.
     *
     * @param pubType publication type (for naming reports)
     * @param records list of parsed records (maps)
     * @param username MyCoRe username
     * @param password MyCoRe password
     * @return ImportResult containing paths to logs and reports
     */
    public ImportResult importRecordsFromMaps(String pubType, List<Map<String, String>> records, String username, String password) {
        Path logFile = null;
        Path excelReportFile = null;

        try {
            if (records == null) records = new ArrayList<>();

            // If a publication type was supplied, ensure it is applied and normalized on all records
            applyNormalizedPubType(records, pubType);

            // perform import via RestClient (respect DRY_RUN)
            if (!DRY_RUN) {
                logFile = restClient.importRecords(records, username, password);
            } else {
                logFile = createDryRunLog("dry_run_log_from_maps.txt", "DRY_RUN: no records imported from maps\n");
            }

            // Generate Excel report with imported metadata and URLs
            try {
                excelReportFile = importReportService.generateImportReport(records, logFile, pubType);
            } catch (Exception e) {
                String msg = "Failed to generate Excel import report: " + e.getMessage();
                logger.warn(msg, e);
            }

        } catch (ImportFailedException e) {
            String msg = e.getMessage();
            logger.error(msg, e);
        } catch (Exception e) {
            String msg = "Unexpected error during import from maps: " + e.getMessage();
            logger.error(msg, e);
        }

        return new ImportResult(
                logFile != null ? logFile.toString() : null,
                null,
                excelReportFile != null ? excelReportFile.toString() : null
        );
    }

    /**
     * Delete MyCoRe objects by ID using HTTP Basic Auth.
     *
     * @param ids list of object IDs to delete
     * @param username MyCoRe username
     * @param password MyCoRe password
     * @return DeletionResult containing path to the deletion log
     */
    public DeletionResult deleteRecordsFromIds(List<String> ids, String username, String password) {
        Path logFile = null;

        try {
            if (ids == null) ids = new ArrayList<>();

            if (!DRY_RUN) {
                logFile = restClient.deleteRecordsByIds(ids, username, password);
            } else {
                logFile = createDryRunLog("dry_run_deletion_log.txt", "DRY_RUN: no records deleted\n");
            }

        } catch (ImportFailedException e) {
            String msg = e.getMessage();
            logger.error(msg, e);
            throw e;
        } catch (Exception e) {
            String msg = "Unexpected error during deletion: " + e.getMessage();
            logger.error(msg, e);
            throw new ImportFailedException(msg, e);
        }

        return new DeletionResult(logFile != null ? logFile.toString() : null);
    }

    /**
     * Mark MyCoRe objects as deleted (soft delete) by setting their state to "deleted".
     * This is the official documented method according to MyCoRe REST v2 API.
     *
     * @param ids list of object IDs to soft-delete
     * @param username MyCoRe username
     * @param password MyCoRe password
     * @return DeletionResult containing path to the deletion log
     */
    public DeletionResult softDeleteRecordsFromIds(List<String> ids, String username, String password) {
        Path logFile = null;

        try {
            if (ids == null) ids = new ArrayList<>();

            if (!DRY_RUN) {
                logFile = restClient.setRecordsStateToDeleted(ids, username, password);
            } else {
                logFile = createDryRunLog("dry_run_soft_deletion_log.txt", "DRY_RUN: no records soft-deleted\n");
            }

        } catch (ImportFailedException e) {
            String msg = e.getMessage();
            logger.error(msg, e);
            throw e;
        } catch (Exception e) {
            String msg = "Unexpected error during soft deletion: " + e.getMessage();
            logger.error(msg, e);
            throw new ImportFailedException(msg, e);
        }

        return new DeletionResult(logFile != null ? logFile.toString() : null);
    }
}
