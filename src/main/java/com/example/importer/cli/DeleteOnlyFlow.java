package com.example.importer.cli;

import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.importer.exception.ImportFailedException;
import com.example.importer.model.DeletionResult;
import com.example.importer.service.importflow.ImportService;

/**
 * CLI flow for deleting MyCoRe objects by ID.
 */
public class DeleteOnlyFlow implements CliFlow {
    private static final Logger LOGGER = LoggerFactory.getLogger(DeleteOnlyFlow.class);

    private final ImportService importService;
    private final CliPrompter prompter;
    private final CliAuth auth;

    public DeleteOnlyFlow(ImportService importService, CliPrompter prompter, CliAuth auth) {
        this.importService = importService;
        this.prompter = prompter;
        this.auth = auth;
    }

    @Override
    public FlowControl run() {
        PrintWriter out = new PrintWriter(System.out, true);

        // Prompt for file containing IDs (one per line)
        String filePath = promptIdFilePath();
        
        List<String> ids;
        try {
            ids = readIdsFromFile(filePath);
        } catch (Exception e) {
            LOGGER.error("Error reading ID file: {}", e.getMessage(), e);
            out.println("Error reading ID file: " + e.getMessage());
            return FlowControl.CONTINUE_LOOP;
        }

        if (ids.isEmpty()) {
            out.println("No IDs found in the file.");
            return FlowControl.CONTINUE_LOOP;
        }

        out.println("Found " + ids.size() + " IDs to delete.");

        // Ask user to choose deletion method
        boolean softDelete = promptDeletionMethod();

        boolean confirm = prompter.promptYesNo("Do you want to proceed with the deletion? (y/n):");
        if (!confirm) {
            out.println("Deletion aborted by user.");
            return FlowControl.CONTINUE_LOOP;
        }

        // Authenticate
        String[] credentials = auth.authenticateUser();
        String username = credentials[0];
        String password = credentials[1];

        // Perform deletion
        try {
            DeletionResult result;
            if (softDelete) {
                result = importService.softDeleteRecordsFromIds(ids, username, password);
                out.println("Soft deletion log (status set to 'deleted'): " + result.logPath());
            } else {
                result = importService.deleteRecordsFromIds(ids, username, password);
                out.println("Hard deletion log (objects removed): " + result.logPath());
            }
        } catch (ImportFailedException e) {
            LOGGER.error("Deletion failed: {}", e.getMessage(), e);
            out.println("Deletion failed: " + e.getMessage());
        } catch (Exception e) {
            LOGGER.error("Unexpected error during deletion: {}", e.getMessage(), e);
            out.println("Unexpected error during deletion: " + e.getMessage());
        }

        return FlowControl.NONE;
    }

    private boolean promptDeletionMethod() {
        PrintWriter out = new PrintWriter(System.out, true);
        while (true) {
            out.println("\nChoose deletion method:");
            out.println("  1) Soft delete (set status to 'deleted') - RECOMMENDED & SAFE");
            out.println("  2) Hard delete (remove objects from repository)");
            String choice = prompter.promptLine("Enter choice (1 or 2): ");
            if (choice.equals("1")) {
                return true;
            } else if (choice.equals("2")) {
                return false;
            } else {
                out.println("Invalid choice, enter 1 or 2");
            }
        }
    }

    private String promptIdFilePath() {
        while (true) {
            PrintWriter out = new PrintWriter(System.out, true);
            out.print("Enter path to file containing IDs (one ID per line): ");
            out.flush();
            String filePath = prompter.promptLine("");
            if (!Files.exists(Path.of(filePath))) {
                out.println("File not found: " + filePath);
                continue;
            }
            return filePath;
        }
    }

    private List<String> readIdsFromFile(String filePath) throws Exception {
        return Files.lines(Path.of(filePath))
            .map(String::trim)
            .filter(line -> !line.isEmpty() && !line.startsWith("#"))
            .collect(Collectors.toList());
    }
}
