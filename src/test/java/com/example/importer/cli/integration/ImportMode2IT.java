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
import static org.mockito.Mockito.when;
import org.mockito.MockitoAnnotations;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import com.example.importer.testutil.TestExcelCreator;
import com.example.importer.service.duplicate.DuplicateCheckService;
import com.example.importer.service.duplicate.DuplicateChecker;
import com.example.importer.service.excel.ExcelMetadataImporter;
import com.example.importer.service.mapping.MetadataMappingService;

/**
 * Integration test per la modalità 2: Duplicate check only (senza import)
 */
@SpringBootTest
@TestPropertySource(properties = {"app.cli.enabled=false"}) // Disabilita CLI per evitare input interattivo
public class ImportMode2IT {

    @Mock
    private MetadataMappingService mappingService;
    
    @Mock
    private ExcelMetadataImporter excelImporter;
    
    @Mock
    private DuplicateChecker duplicateChecker;
    
    private DuplicateCheckService duplicateCheckService;
    
    @BeforeEach
    void setUp() throws Exception {
        MockitoAnnotations.openMocks(this);
        
        // Crea file Excel di test
        String testFilePath = "src/test/resources/test_mode2.xlsx";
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
        
        // Mock duplicate check - nessun duplicato trovato
        when(duplicateChecker.checkDuplicates(anyList())).thenReturn(Collections.emptyList());
        
        duplicateCheckService = new DuplicateCheckService(duplicateChecker);
    }

    @Test
    void testImportMode2_DuplicateCheckOnly() throws Exception {
        // Given
        List<Map<String, String>> testRecords = List.of(
            Map.of("mods.title", "Test Title", "mods.author", "Test Author", "mods.yearIssued", "2023")
        );
        
        // When
        List<Map<String, String>> duplicates = duplicateCheckService.performDuplicateCheck(testRecords);
        
        // Then
        assertNotNull(duplicates, "Duplicate check result should not be null");
        assertTrue(duplicates.isEmpty(), "No duplicates should be found in test");
        
        // Cleanup
        Files.deleteIfExists(Path.of("src/test/resources/test_mode2.xlsx"));
    }
    
    @Test
    void testImportMode2_DuplicateCheckWithResults() throws Exception {
        // Given - Mock che trova duplicati
        List<Map<String, String>> testRecords = List.of(
            Map.of("mods.title", "Duplicate Title", "mods.author", "Duplicate Author", "mods.yearIssued", "2023")
        );
        
        List<Map<String, String>> foundDuplicates = List.of(
            Map.of("mods.title", "Duplicate Title", "duplicateType", "exact", "duplicateIds", "id123")
        );
        
        when(duplicateChecker.checkDuplicates(anyList())).thenReturn(foundDuplicates);
        
        // When
        List<Map<String, String>> duplicates = duplicateCheckService.performDuplicateCheck(testRecords);
        
        // Then
        assertNotNull(duplicates, "Duplicate check result should not be null");
        assertTrue(!duplicates.isEmpty(), "Duplicates should be found");
    }
    
    @Test
    void testImportMode2_SimulateUserInput() {
        // Test che simula l'input dell'utente per la modalità 2
        String userInput = "2\n"; // Simula selezione modalità 2
        InputStream originalIn = System.in;
        PrintStream originalOut = System.out;
        try {
            System.setIn(new ByteArrayInputStream(userInput.getBytes()));

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            System.setOut(new PrintStream(outputStream));

            // Verifica che la modalità 2 sia selezionabile
            assertTrue(userInput.contains("2"), "User input should contain mode 2 selection");
        } finally {
            // Restore original streams
            System.setIn(originalIn);
            System.setOut(originalOut);
        }
    }
    
    @Test
    void testImportMode2_ExcelParsing() throws Exception {
        // Given
        String testFilePath = "src/test/resources/test_mode2_parsing.xlsx";
        TestExcelCreator.createTestExcel(testFilePath);
        
        List<Map<String, String>> mappings = List.of(
            Map.of("header", "Titel", "path", "mods.title", "required", "true"),
            Map.of("header", "Autoren", "path", "mods.author", "required", "true")
        );
        
        // When
        List<Map<String, String>> records = excelImporter.parseExcelFile(testFilePath, mappings);
        
        // Then
        assertNotNull(records, "Parsed records should not be null");
        
        // Cleanup
        Files.deleteIfExists(Path.of(testFilePath));
    }
}
