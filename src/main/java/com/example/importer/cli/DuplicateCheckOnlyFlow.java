package com.example.importer.cli;

import java.io.PrintWriter;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.importer.exception.DuplicateCheckException;
import com.example.importer.service.duplicate.DuplicateCheckService;
import com.example.importer.service.duplicate.DuplicateChecker;
import com.example.importer.service.excel.ExcelMetadataImporter;
import com.example.importer.service.mapping.MetadataMappingService;

public class DuplicateCheckOnlyFlow implements CliFlow {
    private static final Logger LOGGER = LoggerFactory.getLogger(DuplicateCheckOnlyFlow.class);

    private final MetadataMappingService mappingService;
    private final DuplicateCheckService duplicateCheckService;
    private final ExcelMetadataImporter excelMetadataImporter;
    private final DuplicateChecker duplicateChecker;
    private final CliPrompter prompter;

    public DuplicateCheckOnlyFlow(MetadataMappingService mappingService,
                                  DuplicateCheckService duplicateCheckService,
                                  ExcelMetadataImporter excelMetadataImporter,
                                  DuplicateChecker duplicateChecker,
                                  CliPrompter prompter) {
        this.mappingService = mappingService;
        this.duplicateCheckService = duplicateCheckService;
        this.excelMetadataImporter = excelMetadataImporter;
        this.duplicateChecker = duplicateChecker;
        this.prompter = prompter;
    }

    @Override
    public FlowControl run() {
        PrintWriter out = new PrintWriter(System.out, true);
        String filePath = prompter.promptExcelFilePath();

        List<Map<String, String>> mappings = mappingService.loadMapping("core_fields");

        List<Map<String, String>> records =
            excelMetadataImporter.parseExcelFile(filePath, mappings);

        boolean pubTypePresent = records.stream()
            .anyMatch(rec -> rec.getOrDefault("mods.type", "").trim().length() > 0);

        if (!pubTypePresent) {
            boolean considerPubType = prompter.promptYesNo("Publication type not found in Excel. Do you want to consider publication type? (y/n):");
            if (considerPubType) {
                List<String> types = mappingService.getAvailableTypes();
                if (types.isEmpty()) {
                    LOGGER.error("No mapping files found in resources/mappings/");
                    out.println("No mapping files found in resources/mappings/");
                    return FlowControl.EXIT_RUNNER;
                }
                Map<String, String> typeLabels = mappingService.getTypeLabels();
                String userPubType = prompter.promptPublicationType(types, typeLabels);
                records.forEach(rec -> {
                    rec.put("mods.type", userPubType);
                });
            } else {
                records.forEach(rec -> {
                    rec.put("mods.type", "");
                });
            }
        }

        CliFlowSupport.normalizePublicationType(records, null, null);

        List<Map<String, String>> duplicates;
        try {
            duplicates = duplicateCheckService.performDuplicateCheck(records);
        } catch (DuplicateCheckException e) {
            LOGGER.error("Duplicate check failed: {}", e.getMessage(), e);
            out.println("Duplicate check failed: " + e.getMessage());
            out.println("Please check if the Solr server is accessible and try again.");
            return FlowControl.CONTINUE_LOOP;
        }

        if (duplicates.isEmpty()) {
            out.println("No duplicates found.");
            CliFlowSupport.writeDuplicateReport(duplicates, records, duplicateChecker);
        } else {
            out.println("Duplicates found: ");
            duplicates.forEach(out::println);
            CliFlowSupport.writeDuplicateReport(duplicates, records, duplicateChecker);
        }

        return FlowControl.NONE;
    }
}
