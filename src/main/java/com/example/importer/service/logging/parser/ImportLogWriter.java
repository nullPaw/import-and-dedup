package com.example.importer.service.logging.parser;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.example.importer.exception.ImportFailedException;
import com.example.importer.model.RecordContext;

/**
 * Handles import log file creation and record-level log entries.
 */
@Service
public class ImportLogWriter {
    private static final Logger log = LoggerFactory.getLogger(ImportLogWriter.class);
    private static final String SOURCE_FILE = "sourceFileName";
    private static final String SOURCE_ROW = "sourceRowNumber";

    public Path createLogFile() {
        try {
            return Files.createTempFile("import_log_", ".txt");
        } catch (IOException | RuntimeException e) {
            log.error("Unable to create import log file", e);
            throw new ImportFailedException("Unable to create import log file", e);
        }
    }

    public void writeSuccess(Path logFile, Map<String, String> rec, ResponseEntity<String> resp) {
        String id = extractIdFromLocation(resp.getHeaders().getLocation());
        String line = "SUCCESS: ID=" + id + buildRecordContext(rec);
        appendLine(logFile, line, rec, "success");
    }

    public void writeSuccess(Path logFile, RecordContext recordContext, String id) {
        String line = "SUCCESS: ID=" + id + recordContext.toLogContext();
        appendLine(logFile, line, recordContext, "success");
    }

    public void writeError(Path logFile, String message, Map<String, String> rec) {
        String line = message + buildRecordContext(rec);
        appendLine(logFile, line, rec, "error");
    }

    public void writeError(Path logFile, RecordContext recordContext, String message) {
        String line = message + recordContext.toLogContext();
        appendLine(logFile, line, recordContext, "error");
    }

    public void writeDryRun(Path logFile, Map<String, String> rec, Path xmlDump) {
        String xmlPath = (xmlDump != null ? " xmlDump=" + xmlDump.toString() : "");
        String line = "DRY RUN: skipped POST" + xmlPath + buildRecordContext(rec);
        appendLine(logFile, line, rec, "dry-run");
    }

    public String buildRecordContext(Map<String, String> rec) {
        return " sourceFileName=" + getSourceFileName(rec) + " sourceRowNumber=" + getSourceRowNumber(rec);
    }

    private void appendLine(Path logFile, String line, Map<String, String> rec, String logType) {
        try {
            Files.writeString(logFile, line + System.lineSeparator(), StandardOpenOption.APPEND);
        } catch (IOException | RuntimeException ioEx) {
            log.error("Error writing {} to log for record: {}", logType, rec, ioEx);
            throw new ImportFailedException("Error writing " + logType + " to log for record: " + rec, ioEx);
        }
    }

    private void appendLine(Path logFile, String line, RecordContext recordContext, String logType) {
        try {
            Files.writeString(logFile, line + System.lineSeparator(), StandardOpenOption.APPEND);
        } catch (IOException | RuntimeException ioEx) {
            log.error("Error writing {} to log for record: {}", logType, recordContext, ioEx);
            throw new ImportFailedException("Error writing " + logType + " to log for record: " + recordContext, ioEx);
        }
    }

    private String getSourceFileName(Map<String, String> rec) {
        return rec.getOrDefault(SOURCE_FILE, "?");
    }

    private String getSourceRowNumber(Map<String, String> rec) {
        return rec.getOrDefault(SOURCE_ROW, "?");
    }

    private String extractIdFromLocation(URI location) {
        if (location == null) {
            return "UNKNOWN_ID";
        }
        String path = location.getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }
}
