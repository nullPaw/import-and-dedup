package com.example.importer.cli;

import java.io.PrintWriter;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.importer.exception.DuplicateCheckException;
import com.example.importer.model.ImportResult;
import com.example.importer.service.duplicate.DuplicateCheckService;
import com.example.importer.service.duplicate.DuplicateChecker;
import com.example.importer.service.excel.ExcelMetadataImporter;
import com.example.importer.service.importflow.ImportService;
import com.example.importer.service.mapping.MetadataMappingService;

public class ImportWithDuplicateCheckFlow implements CliFlow {
    private static final Logger LOGGER = LoggerFactory.getLogger(ImportWithDuplicateCheckFlow.class);

    private final ImportService importService;
    private final MetadataMappingService mappingService;
    private final DuplicateCheckService duplicateCheckService;
    private final ExcelMetadataImporter excelMetadataImporter;
    private final DuplicateChecker duplicateChecker;
    private final CliPrompter prompter;
    private final CliAuth auth;

    public ImportWithDuplicateCheckFlow(ImportService importService,
                                        MetadataMappingService mappingService,
                                        DuplicateCheckService duplicateCheckService,
                                        ExcelMetadataImporter excelMetadataImporter,
                                        DuplicateChecker duplicateChecker,
                                        CliPrompter prompter,
                                        CliAuth auth) {
        this.importService = importService;
        this.mappingService = mappingService;
        this.duplicateCheckService = duplicateCheckService;
        this.excelMetadataImporter = excelMetadataImporter;
        this.duplicateChecker = duplicateChecker;
        this.prompter = prompter;
        this.auth = auth;
    }

    @Override
    public FlowControl run() {
        PrintWriter out = new PrintWriter(System.out, true);
        List<String> types = mappingService.getAvailableTypes();
        if (types.isEmpty()) {
            LOGGER.error("No mapping files found in resources/mappings/");
            out.println("No mapping files found in resources/mappings/");
            return FlowControl.CONTINUE_LOOP;
        }
        Map<String, String> typeLabels = mappingService.getTypeLabels();
        String pubType = prompter.promptPublicationType(types, typeLabels);

        String filePath = prompter.promptExcelFilePath();

        List<Map<String, String>> mappings = mappingService.loadMapping(pubType);

        List<Map<String, String>> records =
            excelMetadataImporter.parseExcelFile(filePath, mappings);

        CliFlowSupport.normalizePublicationType(records, "Publikationstyp", pubType);

        List<Map<String, String>> duplicates;
        try {
            duplicates = duplicateCheckService.performDuplicateCheck(records);
        } catch (DuplicateCheckException e) {
            LOGGER.error("Duplicate check failed: {}", e.getMessage(), e);
            out.println("Duplicate check failed: " + e.getMessage());
            out.println("Please check if the Solr server is accessible and try again.");
            return FlowControl.CONTINUE_LOOP;
        }

        boolean proceedWithImport = true;
        String fileToImport = filePath;
        Map<String, Path> reportPaths;
        List<Map<String, String>> recordsToImportFromOriginal = null;
        boolean importOnlyNonDuplicatesFromOriginal = false;

        if (!duplicates.isEmpty()) {
            reportPaths = CliFlowSupport.writeDuplicateReport(duplicates, records, duplicateChecker);
            while (true) {
                out.println("Choose import option:");
                out.println("  1) Import all records from original file");
                Path nonDup = reportPaths.get("nonDuplicates");
                if (nonDup != null && java.nio.file.Files.exists(nonDup)) {
                    out.println("  2) Import only non-duplicates from file: " + nonDup.toAbsolutePath());
                } else {
                    out.println("  2) Import only non-duplicates (non-duplicates file not available)");
                }
                out.println("  3) Abort import");
                String choiceLine = prompter.promptLine("Enter choice (1/2/3): ");
                if (choiceLine.equals("1")) {
                    fileToImport = filePath;
                    break;
                } else if (choiceLine.equals("2")) {
                    if (nonDup != null && java.nio.file.Files.exists(nonDup)) {
                        Map<String, Set<Integer>> rowsByFile = new HashMap<>();
                        Set<String> dupKeys = new HashSet<>();
                        for (Map<String, String> d : duplicates) {
                            dupKeys.add(d.getOrDefault("sourceFilePath", d.getOrDefault("sourceFileName", "")) + "|" + d.getOrDefault("sourceRowNumber", ""));
                        }
                        for (Map<String, String> r : records) {
                            String key = r.getOrDefault("sourceFilePath", r.getOrDefault("sourceFileName", "")) + "|" + r.getOrDefault("sourceRowNumber", "");
                            if (!dupKeys.contains(key)) {
                                String fp = r.getOrDefault("sourceFilePath", r.getOrDefault("sourceFileName", ""));
                                int rownum = Integer.parseInt(r.getOrDefault("sourceRowNumber", "0"));
                                rowsByFile.computeIfAbsent(fp, k -> new HashSet<>()).add(rownum);
                            }
                        }

                        recordsToImportFromOriginal = new java.util.ArrayList<>();
                        for (Map.Entry<String, Set<Integer>> e : rowsByFile.entrySet()) {
                            String originalPath = e.getKey();
                            Set<Integer> rowNums = e.getValue();
                            try {
                                List<Map<String, String>> parsed = excelMetadataImporter.parseRowsFromOriginal(originalPath, mappingService.loadMapping(pubType), rowNums);
                                recordsToImportFromOriginal.addAll(parsed);
                            } catch (Exception ex) {
                                LOGGER.error("Error reading original file {} for selected rows: {}", originalPath, ex.getMessage(), ex);
                                out.println("Error reading original file " + originalPath + " for selected rows: " + ex.getMessage());
                            }
                        }

                        importOnlyNonDuplicatesFromOriginal = true;
                        out.println("Prepared " + (recordsToImportFromOriginal == null ? 0 : recordsToImportFromOriginal.size()) + " non-duplicate records to import from original file(s).\nCredentials will be requested next to proceed with import.");
                        break;
                    } else {
                        out.println("Non-duplicates file not available. Please choose another option.");
                    }
                } else if (choiceLine.equals("3")) {
                    proceedWithImport = false;
                    break;
                } else {
                    out.println("Invalid choice, enter 1, 2 or 3");
                }
            }
        } else {
            out.println("No duplicates found.");
            reportPaths = CliFlowSupport.writeDuplicateReport(duplicates, records, duplicateChecker);
        }

        if (!proceedWithImport) {
            out.println("Import aborted by user.");
            return FlowControl.CONTINUE_LOOP;
        }
        if (importOnlyNonDuplicatesFromOriginal && recordsToImportFromOriginal != null && !recordsToImportFromOriginal.isEmpty()) {
            String[] credentials = auth.authenticateUser();
            String username = credentials[0];
            String password = credentials[1];
            out.println("Importing " + recordsToImportFromOriginal.size() + " non-duplicate records from original file(s)...");
            try {
                ImportResult rr = importService.importRecordsFromMaps(pubType, recordsToImportFromOriginal, username, password);
                out.println("Import log:  " + rr.logPath());
            } catch (Exception ex) {
                LOGGER.error("Import failed: {}", ex.getMessage(), ex);
                out.println("Import failed: " + ex.getMessage());
            }
            return FlowControl.CONTINUE_LOOP;
        }

        String[] credentials = auth.authenticateUser();
        String username = credentials[0];
        String password = credentials[1];

        try {
            ImportResult resultImport = importService.importMetadata(
                pubType, fileToImport, false, username, password
            );
            out.println("Import log:  " + resultImport.logPath());
            if (resultImport.duplicatePath() != null) {
                out.println("Duplicates:  " + resultImport.duplicatePath());
            }
            if (resultImport.excelReportPath() != null) {
                out.println("Excel report: " + resultImport.excelReportPath());
            }
        } catch (com.example.importer.exception.ImportFailedException e) {
            LOGGER.error("Import failed: {}", e.getMessage(), e);
            out.println("Import failed: " + e.getMessage());
        }

        return FlowControl.NONE;
    }
}
