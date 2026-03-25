package com.example.importer.service.importflow;

import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.importer.model.ImportResult;
import com.example.importer.service.duplicate.DuplicateReportService;
import com.example.importer.service.excel.ExcelMetadataImporter;
import com.example.importer.service.http.RestClient;
import com.example.importer.service.logging.ValidationLogWriter;
import com.example.importer.service.mapping.MetadataMappingService;

public class ImportServiceTest {

    private MetadataMappingService mappingService;
    private ExcelMetadataImporter excelImporter;
    private RestClient restClient;
    private DuplicateReportService duplicateReportService;
    private ValidationLogWriter validationLogWriter;
    private ImportReportService importReportService;
    private ImportService importService;

    @BeforeEach
    public void setup() {
        mappingService = mock(MetadataMappingService.class);
        excelImporter = mock(ExcelMetadataImporter.class);
        restClient = mock(RestClient.class);
        duplicateReportService = mock(DuplicateReportService.class);
        validationLogWriter = mock(ValidationLogWriter.class);
        importReportService = mock(ImportReportService.class);

        importService = new ImportService(mappingService, excelImporter, restClient, duplicateReportService, validationLogWriter, importReportService);
    }

    @Test
    public void testMappingExists_Delegates() {
        when(mappingService.mappingExists("type")).thenReturn(true);
        assertTrue(importService.mappingExists("type"));
        verify(mappingService).mappingExists("type");
    }

    @Test
    public void testImportMetadata_SuccessWithoutDupCheck() throws Exception {
        String pubType = "type";
        String excelPath = "file.xlsx";
        boolean dupCheck = false;
        String username = "user";
        String password = "pass";

        List<Map<String, String>> mappings = Collections.emptyList();
        List<Map<String, String>> records = Collections.emptyList();
        Path logPath = Path.of("log.txt");

        when(mappingService.mappingExists(pubType)).thenReturn(true);
        when(mappingService.loadMapping(pubType)).thenReturn(mappings);
        when(excelImporter.parseExcelFile(excelPath, mappings)).thenReturn(records);
        when(excelImporter.validateRecords(records, mappings))
            .thenReturn(new ExcelMetadataImporter.ValidationResult(records, Collections.emptyList()));
        when(restClient.importRecords(records, username, password)).thenReturn(logPath);

        ImportResult result = importService.importMetadata(pubType, excelPath, dupCheck, username, password);

        assertEquals(logPath.toString(), result.logPath());
        assertNull(result.duplicatePath());
        // Excel report path might be null if generation fails

        verify(mappingService).mappingExists(pubType);
        verify(mappingService).loadMapping(pubType);
        verify(excelImporter).parseExcelFile(excelPath, mappings);
        verify(restClient).importRecords(records, username, password);
        verifyNoInteractions(duplicateReportService);
    }

    @Test
    public void testImportMetadata_SuccessWithDupCheck() throws Exception {
        String pubType = "type";
        String excelPath = "file.xlsx";
        boolean dupCheck = true;
        String username = "user";
        String password = "pass";

        List<Map<String, String>> mappings = Collections.emptyList();
        List<Map<String, String>> records = Collections.emptyList();
        Path logPath = Path.of("log.txt");
        Path dupPath = Path.of("dup.xlsx");
        Path nonDupPath = Path.of("nondup.xlsx");

        when(mappingService.mappingExists(pubType)).thenReturn(true);
        when(mappingService.loadMapping(pubType)).thenReturn(mappings);
        when(excelImporter.parseExcelFile(excelPath, mappings)).thenReturn(records);
        when(excelImporter.validateRecords(records, mappings))
            .thenReturn(new ExcelMetadataImporter.ValidationResult(records, Collections.emptyList()));
        when(restClient.importRecords(records, username, password)).thenReturn(logPath);
        when(duplicateReportService.generateReports(records, pubType))
            .thenReturn(new DuplicateReportService.ReportResult(dupPath, nonDupPath));

        ImportResult result = importService.importMetadata(pubType, excelPath, dupCheck, username, password);

        assertEquals(logPath.toString(), result.logPath());
        assertEquals(dupPath.toString(), result.duplicatePath());
        // Excel report path might be null if generation fails

        verify(mappingService).mappingExists(pubType);
        verify(mappingService).loadMapping(pubType);
        verify(excelImporter).parseExcelFile(excelPath, mappings);
        verify(restClient).importRecords(records, username, password);
        verify(duplicateReportService).generateReports(records, pubType);
    }

    @Test
    public void testImportMetadata_ThrowsException() throws Exception {
        String pubType = "type";
        String excelPath = "file.xlsx";
        boolean dupCheck = false;
        String username = "user";
        String password = "pass";

        when(mappingService.mappingExists(pubType)).thenReturn(true);
        when(mappingService.loadMapping(pubType)).thenThrow(new RuntimeException("fail"));

        ImportResult result = importService.importMetadata(pubType, excelPath, dupCheck, username, password);
        
        // When an exception occurs, the service should handle it gracefully and return a result with null logPath
        assertNull(result.logPath());
        assertNull(result.duplicatePath());
    }
}
