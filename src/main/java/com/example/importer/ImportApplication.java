package com.example.importer;

import java.io.Console;
import java.io.PrintWriter;
import java.util.NoSuchElementException;
import java.util.Scanner;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

import com.example.importer.cli.CliAuth;
import com.example.importer.cli.CliFlow;
import com.example.importer.cli.CliPrompter;
import com.example.importer.cli.DeleteOnlyFlow;
import com.example.importer.cli.DuplicateCheckOnlyFlow;
import com.example.importer.cli.ExitRequest;
import com.example.importer.cli.FlowControl;
import com.example.importer.cli.ImportOnlyFlow;
import com.example.importer.cli.ImportWithDuplicateCheckFlow;
import com.example.importer.exception.DuplicateCheckException;
import com.example.importer.service.duplicate.DuplicateCheckService;
import com.example.importer.service.duplicate.DuplicateChecker;
import com.example.importer.service.excel.ExcelMetadataImporter;
import com.example.importer.service.importflow.ImportService;
import com.example.importer.service.mapping.MetadataMappingService;

/**
 * Main application class for metadata import into MyCoRe.
 *
 * This class launches a command-line interface (CLI) that allows users to import metadata,
 * perform duplicate checks, or both. It prompts the user for publication type, Excel file path,
 * mode of operation, and MyCoRe credentials. The application runs interactively until the user exits.
 *
 * Usage:
 * 
 *   Choose mode: import metadata, duplicate check only, or import with duplicate check.
 *   Enter Excel file path and other required inputs as prompted.
 *   View import logs and duplicate reports after operations.
 * 
 *
 * Handles exceptions and displays error messages for mapping, Excel parsing, import failures,
 * duplicate check failures, and unexpected errors.
 */
@SpringBootApplication
public class ImportApplication {

    private static final Logger LOGGER = LoggerFactory.getLogger(ImportApplication.class);

    /**
     * Main method to start the Spring Boot application.
     *
     * @param args command line arguments (not used)
     */
    public static void main(String[] args) {
        SpringApplication.run(ImportApplication.class, args);
    }

    /**
     * CommandLineRunner bean that runs the interactive CLI for metadata import and duplicate checking.
     * This bean is conditional and will not be created during test execution.
     *
     * @param importService the service to perform metadata import
     * @param mappingService the service to manage metadata mappings
     * @param duplicateCheckService the service to perform duplicate checks
     * @param excelMetadataImporter the service to parse Excel metadata files
     * @return a CommandLineRunner that executes the CLI logic
     */
    @Bean
    @ConditionalOnProperty(
        name = "app.cli.enabled",
        matchIfMissing = true
    )

    public CommandLineRunner runner(ImportService importService,
                                    MetadataMappingService mappingService,
                                    DuplicateCheckService duplicateCheckService,
                                    ExcelMetadataImporter excelMetadataImporter,
                                    DuplicateChecker duplicateChecker) {
        return args -> {
            try (Scanner scanner = new Scanner(System.in)) {
                Console console = System.console();
                PrintWriter out = (console != null) ? console.writer() : new PrintWriter(System.out, true);

                // Exit hook used in various prompts
                Runnable exitHook = () -> {
                    LOGGER.info("Exiting.");
                    throw new ExitRequest();
                };

                CliPrompter prompter = new CliPrompter(scanner, console, exitHook);
                CliAuth auth = new CliAuth(importService, prompter);

                try {
                    while (true) {
                        // Initial prompt: choose mode
                        out.println("What would you like to do?");
                        out.println("  1) Import metadata");
                        out.println("  2) Duplicate check only");
                        out.println("  3) Import with duplicate check");
                        out.println("  4) Delete objects by ID");

                        String modeLine;
                        int modeChoice;

                        while (true) {
                            out.print("Enter choice (1, 2, 3, 4 or 'stop' to exit at any time): ");
                            out.flush();
                            modeLine = scanner.nextLine().trim();
                            if (modeLine.equalsIgnoreCase("stop")) exitHook.run();
                            try {
                                modeChoice = Integer.parseInt(modeLine);
                                if (modeChoice >= 1 && modeChoice <= 4) {
                                    break;
                                }
                            } catch (NumberFormatException ignored) { }
                            out.println("Invalid choice, enter 1, 2, 3 or 4");
                        }

                        CliFlow flow;
                        if (modeChoice == 1) {
                            flow = new ImportOnlyFlow(importService, mappingService, prompter, auth);
                        } else if (modeChoice == 2) {
                            flow = new DuplicateCheckOnlyFlow(mappingService, duplicateCheckService,
                                excelMetadataImporter, duplicateChecker, prompter);
                        } else if (modeChoice == 3) {
                            flow = new ImportWithDuplicateCheckFlow(importService, mappingService,
                                duplicateCheckService, excelMetadataImporter, duplicateChecker, prompter, auth);
                        } else {
                            flow = new DeleteOnlyFlow(importService, prompter, auth);
                        }

                        FlowControl flowControl = flow.run();
                        if (flowControl == FlowControl.EXIT_RUNNER) {
                            return;
                        }
                        if (flowControl == FlowControl.CONTINUE_LOOP) {
                            continue;
                        }

                        // flow di logout
                        out.print("Do you want to stop or do something else? (stop/continue): ");
                        out.flush();
                        String continueLine = scanner.nextLine().trim();
                        if (continueLine.equalsIgnoreCase("stop")) {
                            exitHook.run();
                        }
                    }

                } catch (ExitRequest e) {
                    return;
                } catch (com.example.importer.exception.MappingNotFoundException e) {
                    LOGGER.error("Mapping error: {}", e.getMessage());
                } catch (com.example.importer.exception.ExcelParsingException e) {
                    LOGGER.error("Excel parsing error: {}", e.getMessage());
                } catch (com.example.importer.exception.ImportFailedException e) {
                    LOGGER.error("Import failed: {}", e.getMessage());
                } catch (DuplicateCheckException e) {
                    LOGGER.error("Duplicate check failed: {}", e.getMessage());
                } catch (NoSuchElementException e) {
                    // Scanner.nextLine() throws NoSuchElementException when input is closed (EOF).
                    // Handle this gracefully when running in non-interactive environments.
                    LOGGER.warn("Input closed (no more input). Exiting.");
                    return;
                } catch (Exception e) {
                    LOGGER.error("Unexpected error: {}", e.getMessage(), e);
                }
            }
        };
    }
}
