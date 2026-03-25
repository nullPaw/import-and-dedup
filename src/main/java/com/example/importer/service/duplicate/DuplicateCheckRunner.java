package com.example.importer.service.duplicate;

import java.io.PrintWriter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import com.example.importer.exception.ExcelParsingException;
import com.example.importer.exception.MappingNotFoundException;
import com.example.importer.service.excel.ExcelMetadataImporter;
import com.example.importer.service.excel.ExcelReportExporter;
import com.example.importer.service.mapping.MetadataMappingService;

/**
 * Runner class to perform duplicate metadata checking from the command line.
 *
 * This class loads core field mappings, parses an Excel file containing metadata records,
 * optionally prompts the user to assign a publication type if missing, performs duplicate checking,
 * and exports the results to an Excel report.
 *
 * Usage: java DuplicateCheckRunner <excel-file-path>
 *
 * The duplicate check compares records based on key metadata fields and flags duplicates.
 */
public class DuplicateCheckRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(DuplicateCheckRunner.class);

    /**
     * Main method to run the duplicate check from the command line.
     *
     * @param args command line arguments; expects one argument:
     *             
     *               args[0]: path to the Excel file containing metadata records
     *             
     *
     * The method loads core field mappings, parses the Excel file, prompts the user to assign
     * a publication type if missing, performs duplicate checking, and exports the results to an Excel file.
     *
     * Outputs status messages and errors to the console.
     */
    public static void main(String[] args) {
        if (args.length < 1) {
            LOGGER.error("Usage: java DuplicateCheckRunner <excel-file-path>");
            return;
        }

        String excelFilePath = args[0];

        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext("com.example.importer")) {
            DuplicateCheckService duplicateCheckService = context.getBean(DuplicateCheckService.class);
            ExcelMetadataImporter excelMetadataImporter = context.getBean(ExcelMetadataImporter.class);
            ExcelReportExporter resultExporter = context.getBean(ExcelReportExporter.class);
            MetadataMappingService metadataMappingService = context.getBean(MetadataMappingService.class);

            PrintWriter out = new PrintWriter(System.out, true);
            // Get available publication types
            List<String> availableTypes = metadataMappingService.getAvailableTypes();
            if (availableTypes.isEmpty()) {
                out.println("No publication types available.");
                return;
            }

            // Ask user to select publication type (display labels if available)
            Map<String, String> typeLabels = metadataMappingService.getTypeLabels();
            out.println("Available publication types:");
            for (int i = 0; i < availableTypes.size(); i++) {
                String typeKey = availableTypes.get(i);
                String displayName = typeLabels.getOrDefault(typeKey, typeKey);
                out.println((i + 1) + ". " + displayName);
            }
            try (Scanner scanner = new Scanner(System.in)) {
                out.print("Select publication type (number): ");
                out.flush();
                int choice = scanner.nextInt() - 1;
                scanner.nextLine(); // new line

                if (choice < 0 || choice >= availableTypes.size()) {
                    out.println("Invalid choice.");
                    return;
                }

                String selectedType = availableTypes.get(choice);
                out.println("Selected publication type: " + selectedType);

            // Load the complete mapping (core + type-specific)
            List<Map<String, String>> mappings = metadataMappingService.loadMapping(selectedType);

            // Parse Excel file with complete mapping
            List<Map<String, String>> records = excelMetadataImporter.parseExcelFile(excelFilePath, mappings);

            // The publication type should now be properly mapped from the YAML config
            out.println("Parsed " + records.size() + " records with publication type: " + selectedType);

            // Perform duplicate check
            List<Map<String, String>> duplicates = duplicateCheckService.performDuplicateCheck(records);

            String outputFilePath = "src\\main\\resources\\reports\\duplicates.xlsx";
            if (duplicates.isEmpty()) {
                out.println("No duplicates found.");
                // Export an empty or informative Excel file
                try {
                    // Create a single record with a message
                    Map<String, String> noDupMessage = new HashMap<>();
                    noDupMessage.put("Message", "No duplicates found.");
                    resultExporter.exportToExcel(List.of(noDupMessage), outputFilePath);
                    out.println("No duplicates report exported to Excel file: " + outputFilePath);
                } catch (Exception e) {
                    LOGGER.error("Failed to export no duplicates report to Excel: {}", e.getMessage(), e);
                }
            } else {
                out.println("Duplicates found:");
                for (Map<String, String> dup : duplicates) {
                    out.println(dup);
                }
                // Export duplicates to Excel file
                try {
                    resultExporter.exportToExcel(duplicates, outputFilePath);
                    out.println("Duplicates exported to Excel file: " + outputFilePath);
                } catch (Exception e) {
                    LOGGER.error("Failed to export duplicates to Excel: {}", e.getMessage(), e);
                }
            }
            }
        } catch (MappingNotFoundException | ExcelParsingException e) {
            LOGGER.error("Error loading mapping or parsing Excel file: {}", e.getMessage(), e);
        } catch (Exception e) {
            LOGGER.error("Error during duplicate check: {}", e.getMessage(), e);
        }
    }
}
