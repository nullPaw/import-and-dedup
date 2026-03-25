package com.example.importer.cli;

import java.io.PrintWriter;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.importer.model.ImportResult;
import com.example.importer.service.importflow.ImportService;
import com.example.importer.service.mapping.MetadataMappingService;

public class ImportOnlyFlow implements CliFlow {
    private static final Logger LOGGER = LoggerFactory.getLogger(ImportOnlyFlow.class);

    private final ImportService importService;
    private final MetadataMappingService mappingService;
    private final CliPrompter prompter;
    private final CliAuth auth;

    public ImportOnlyFlow(ImportService importService,
                          MetadataMappingService mappingService,
                          CliPrompter prompter,
                          CliAuth auth) {
        this.importService = importService;
        this.mappingService = mappingService;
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

        String[] credentials = auth.authenticateUser();
        String username = credentials[0];
        String password = credentials[1];

        String filePath = prompter.promptExcelFilePath();

        try {
            ImportResult resultImport = importService.importMetadata(
                pubType, filePath, false, username, password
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
