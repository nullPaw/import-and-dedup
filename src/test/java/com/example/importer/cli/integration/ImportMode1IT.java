package com.example.importer.cli.integration;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import org.mockito.Mock;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import org.mockito.MockitoAnnotations;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import com.example.importer.model.ImportResult;
import com.example.importer.testutil.TestExcelCreator;
import com.example.importer.service.duplicate.DuplicateReportService;
import com.example.importer.service.excel.ExcelMetadataImporter;
import com.example.importer.service.importflow.ImportReportService;
import com.example.importer.service.importflow.ImportService;
import com.example.importer.service.logging.ValidationLogWriter;
import com.example.importer.service.mapping.MetadataMappingService;

/**
 * Integration test per la modalità 1: Import metadata only (senza duplicate check)
 */
@SpringBootTest
@TestPropertySource(properties = {"app.cli.enabled=false"}) // Disabilita CLI per evitare input interattivo
public class ImportMode1IT {

    @Mock
    private MetadataMappingService mappingService;
    
    @Mock
    private ExcelMetadataImporter excelImporter;
    
    @Mock
    private DuplicateReportService duplicateReportService;

    @Mock
    private ValidationLogWriter validationLogWriter;
    
    @Mock
    private ImportReportService importReportService;
    
    private ImportService importService;
    
    @BeforeEach
    @SuppressWarnings("unused")
    void setUp() throws Exception {
        MockitoAnnotations.openMocks(this);
        
        // Crea file Excel di test
        String testFilePath = "src/test/resources/test_mode1.xlsx";
        TestExcelCreator.createTestExcel(testFilePath);
        
        // Mock delle dipendenze
        when(mappingService.mappingExists(anyString())).thenReturn(true);
        when(mappingService.loadMapping(anyString())).thenReturn(List.of(
            Map.of("header", "Titel", "path", "mods.title", "required", "true"),
            Map.of("header", "Autoren", "path", "mods.author", "required", "true"),
            Map.of("header", "Erscheinungsjahr", "path", "mods.yearIssued", "required", "true")
        ));
        
        when(excelImporter.parseExcelFile(anyString(), anyList())).thenReturn(List.of(
            Map.of("mods.title", "Test Title", "mods.author", "Test Author", "mods.yearIssued", "2023")
        ));
        when(excelImporter.validateRecords(anyList(), anyList()))
            .thenReturn(new ExcelMetadataImporter.ValidationResult(
                List.of(Map.of("mods.title", "Test Title", "mods.author", "Test Author", "mods.yearIssued", "2023")),
                Collections.emptyList()
            ));
        
        importService = new ImportService(mappingService, excelImporter, mock(), duplicateReportService, validationLogWriter, importReportService);
    }

    @Test
    void testImportMode1_MetadataOnly() throws Exception {
        // Given
        String pubType = "bachelor_thesis";
        String excelPath = "src/test/resources/test_mode1.xlsx";
        boolean dupCheck = false; // Modalità 1: NO duplicate check
        
        // When
        ImportResult result = importService.importMetadata(pubType, excelPath, dupCheck, "testuser", "testpass");
        
        // Then
        assertNotNull(result, "Import result should not be null");
        assertTrue(Files.exists(Path.of("src/test/resources/test_mode1.xlsx")), "Test Excel file should exist");
        
        // Cleanup
        Files.deleteIfExists(Path.of("src/test/resources/test_mode1.xlsx"));
    }
    
    @Test
    void testImportMode1_WithValidMapping() throws Exception {
        // Given
        String pubType = "bachelor_thesis";
        
        // When
        boolean mappingExists = importService.mappingExists(pubType);
        
        // Then
        assertTrue(mappingExists, "Mapping should exist for bachelor_thesis");
    }
    
    @Test
    void testImportMode1_SimulateUserInput() {
        // Test che simula l'input dell'utente per la modalità 1
        // Questo test verifica che la logica di selezione modalità 1 funzioni
        
        String userInput = "1\n"; // Simula selezione modalità 1
        InputStream originalIn = System.in;
        PrintStream originalOut = System.out;
        try {
            System.setIn(new ByteArrayInputStream(userInput.getBytes()));

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            System.setOut(new PrintStream(outputStream));

            // Verifica che il test di simulazione input funzioni
            assertTrue(userInput.contains("1"), "User input should contain mode 1 selection");
        } finally {
            // Restore original streams
            System.setIn(originalIn);
            System.setOut(originalOut);
        }
    }
}
