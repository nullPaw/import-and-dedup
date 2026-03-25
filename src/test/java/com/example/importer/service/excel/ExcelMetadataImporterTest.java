package com.example.importer.service.excel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.example.importer.exception.ExcelParsingException;
import com.example.importer.testutil.TestExcelCreator;

public class ExcelMetadataImporterTest {

    private final ExcelMetadataImporter importer = new ExcelMetadataImporter();

    @Test
    public void testParseExcelFile_Valid() throws Exception {
        // Create test Excel file with correct German headers
        String filePath = "src/test/resources/test.xlsx";
        TestExcelCreator.createTestExcel(filePath);

        // Prepare mappings corresponding to REAL German headers that the program expects
        List<Map<String, String>> mappings = new ArrayList<>();
        
        // Title mapping (real German header)
        Map<String, String> titleMap = new HashMap<>();
        titleMap.put("header", "Titel");  // Real German header
        titleMap.put("path", "mods.title");
        titleMap.put("required", "true");
        mappings.add(titleMap);

        // Authors mapping (real German header with delimiter)
        Map<String, String> authorMap = new HashMap<>();
        authorMap.put("header", "Autoren");  // Real German header
        authorMap.put("path", "mods.author");
        authorMap.put("required", "true");
        authorMap.put("delimiter", ";");  // Real delimiter from core_fields.yaml
        mappings.add(authorMap);

        // Year mapping (real German header)
        Map<String, String> yearMap = new HashMap<>();
        yearMap.put("header", "Erscheinungsjahr");  // Real German header
        yearMap.put("path", "mods.yearIssued");
        yearMap.put("required", "true");
        yearMap.put("validator", "^[0-9]{4}$");  // Real validator from core_fields.yaml
        mappings.add(yearMap);

        List<Map<String, String>> records = importer.parseExcelFile(filePath, mappings);

        assertNotNull(records);
        assertFalse(records.isEmpty());
        assertTrue(records.get(0).containsKey("mods.title"));
        assertTrue(records.get(0).containsKey("mods.author"));
        assertTrue(records.get(0).containsKey("mods.yearIssued"));
        
        // Verify actual data content
        assertEquals("Test Bachelor Thesis", records.get(0).get("mods.title"));
        assertEquals("Max Mustermann", records.get(0).get("mods.author"));
        assertEquals("2023", records.get(0).get("mods.yearIssued"));
    }

    @Test
    public void testParseExcelFile_MissingHeaderRow() {
        String filePath = "src/test/resources/empty.xlsx"; // Assume this file has no header row

        List<Map<String, String>> mappings = Collections.emptyList();

        assertThrows(ExcelParsingException.class, () -> {
            importer.parseExcelFile(filePath, mappings);
        });
    }

    @Test
    public void testParseExcelFile_MissingRequiredColumn() {
        String filePath = "src/test/resources/test.xlsx";

        List<Map<String, String>> mappings = new ArrayList<>();
        Map<String, String> map1 = new HashMap<>();
        map1.put("header", "NonExistingColumn");
        map1.put("path", "mods.somefield");
        map1.put("required", "true");
        mappings.add(map1);

        assertThrows(ExcelParsingException.class, () -> {
            importer.parseExcelFile(filePath, mappings);
        });
    }

    @Test
    public void testParseExcelFile_IOError() {
        String filePath = "non_existing_file.xlsx";

        List<Map<String, String>> mappings = Collections.emptyList();

        assertThrows(ExcelParsingException.class, () -> {
            importer.parseExcelFile(filePath, mappings);
        });
    }
}
