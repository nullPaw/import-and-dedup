package com.example.importer.service.logging;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.example.importer.service.excel.ExcelMetadataImporter;

/**
 * Writes and appends validation logs for skipped records.
 */
@Service
public class ValidationLogWriter {
    private static final Logger logger = LoggerFactory.getLogger(ValidationLogWriter.class);

    public Path writePreliminaryValidationLog(ExcelMetadataImporter.ValidationResult validation) {
        Path preliminaryLog = null;
        try {
            preliminaryLog = Files.createTempFile("import_preliminary_log_", ".txt");
            for (Map<String, String> bad : validation.invalidRecords) {
                String line = "SKIPPED: " + bad.getOrDefault("sourceFileName", "?")
                    + " row=" + bad.getOrDefault("sourceRowNumber", "?")
                    + " reason=" + bad.getOrDefault("validationErrors", "unknown")
                    + System.lineSeparator();
                Files.writeString(preliminaryLog, line, java.nio.file.StandardOpenOption.APPEND);
            }
        } catch (java.io.IOException e) {
            logger.warn("Could not write preliminary validation log: {}", e.getMessage());
        }
        return preliminaryLog;
    }

    public void appendPreliminaryLog(Path preliminaryLog, Path logFile) throws Exception {
        if (preliminaryLog != null && Files.exists(preliminaryLog) && logFile != null && Files.exists(logFile)) {
            List<String> preLines = Files.readAllLines(preliminaryLog);
            Files.write(logFile, preLines, java.nio.file.StandardOpenOption.APPEND);
        }
    }
}
