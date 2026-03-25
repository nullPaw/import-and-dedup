package com.example.importer.service.logging;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.example.importer.exception.ImportFailedException;

/**
 * Handles deletion log file creation and ID-level log entries.
 */
@Service
public class DeletionLogWriter {
    private static final Logger log = LoggerFactory.getLogger(DeletionLogWriter.class);

    public Path createLogFile() {
        try {
            return Files.createTempFile("deletion_log_", ".txt");
        } catch (IOException | RuntimeException e) {
            log.error("Unable to create deletion log file", e);
            throw new ImportFailedException("Unable to create deletion log file", e);
        }
    }

    public void writeSuccess(Path logFile, String id, int statusCode) {
        String line = "SUCCESS: ID=" + id + " status=" + statusCode;
        appendLine(logFile, line, id, "success");
    }

    public void writeError(Path logFile, String id, String message) {
        String line = message + " ID=" + (id == null ? "?" : id);
        appendLine(logFile, line, id, "error");
    }

    public void writeDryRun(Path logFile, String id) {
        String line = "DRY RUN: skipped DELETE ID=" + id;
        appendLine(logFile, line, id, "dry-run");
    }

    private void appendLine(Path logFile, String line, String id, String logType) {
        try {
            Files.writeString(logFile, line + System.lineSeparator(), StandardOpenOption.APPEND);
        } catch (IOException | RuntimeException ioEx) {
            log.error("Error writing {} to log for id: {}", logType, id, ioEx);
            throw new ImportFailedException("Error writing " + logType + " to log for id: " + id, ioEx);
        }
    }
}
