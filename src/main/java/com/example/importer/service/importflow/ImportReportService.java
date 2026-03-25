package com.example.importer.service.importflow;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.example.importer.service.excel.ExcelReportExporter;
import com.example.importer.service.logging.parser.ImportLogParser;

/**
 * Builds Excel import reports enriched with import results.
 */
@Service
public class ImportReportService {
    private static final Logger logger = LoggerFactory.getLogger(ImportReportService.class);
    private static final String REPORTS_DIR = "reports";
    private static final String IMPORT_REPORTS_DIR = "importReports";
    private static final String SOURCE_FILE = "sourceFileName";
    private static final String SOURCE_ROW = "sourceRowNumber";
    private static final String IMPORT_FAILED = "IMPORT_FAILED";

    private final ExcelReportExporter excelReportExporter;

    public ImportReportService(ExcelReportExporter excelReportExporter) {
        this.excelReportExporter = excelReportExporter;
    }

    public Path generateImportReport(List<Map<String, String>> records, Path logFile, String pubType) throws Exception {
        List<Map<String, String>> enrichedRecords = new ArrayList<>();

        // Parse the log file to extract IDs or SKIPPED/Error statuses and map them to sourceFileName|sourceRowNumber keys
        List<String> logLines = Files.readAllLines(logFile);
        ImportLogParser logParser = new ImportLogParser();
        Map<String, String> keyToUrlOrStatus = logParser.parse(logLines);

        // Enrich records with URLs or SKIPPED/FAILED statuses by matching sourceFileName|sourceRowNumber
        for (int i = 0; i < records.size(); i++) {
            Map<String, String> enrichedRecord = new HashMap<>(records.get(i));
            String key = enrichedRecord.getOrDefault(SOURCE_FILE, "?") + "|" + enrichedRecord.getOrDefault(SOURCE_ROW, "?");
            String status = keyToUrlOrStatus.get(key);
            if (status != null) {
                enrichedRecord.put("importedObjectUrl", status);
            } else {
                enrichedRecord.put("importedObjectUrl", IMPORT_FAILED);
            }
            enrichedRecords.add(enrichedRecord);
        }

        // Generate Excel report using ExcelReportExporter
        String timestamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
        String filename = String.format("import_report_%s_%s.xlsx", pubType, timestamp);
        Path reportsDir = java.nio.file.Paths.get(REPORTS_DIR, IMPORT_REPORTS_DIR);
        if (!Files.exists(reportsDir)) {
            Files.createDirectories(reportsDir);
        }
        Path excelReportPath = reportsDir.resolve(filename);

        excelReportExporter.exportToExcel(enrichedRecords, excelReportPath.toString());

        logger.info("Excel import report generated: {}", excelReportPath.toAbsolutePath());
        return excelReportPath;
    }
}
