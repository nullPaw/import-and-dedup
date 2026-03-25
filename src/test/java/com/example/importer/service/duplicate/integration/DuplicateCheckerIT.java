package com.example.importer.service.duplicate.integration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import com.example.importer.exception.DuplicateCheckException;
import com.example.importer.service.duplicate.DuplicateChecker;
import com.example.importer.service.duplicate.DuplicateReportWriter;
import com.example.importer.service.solr.RateLimiter;
import com.example.importer.service.solr.SolrQueryBuilder;
import com.example.importer.service.solr.SolrResponseParser;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Integration tests for {@link DuplicateChecker} focusing on Excel report generation,
 * file system interactions, and simulated Solr responses.
 */
public class DuplicateCheckerIT {
    private static final Logger LOGGER = LoggerFactory.getLogger(DuplicateCheckerIT.class);

    private RestTemplate restTemplate;
    private ObjectMapper objectMapper;
    private DuplicateChecker duplicateChecker;

    @BeforeEach
    public void setup() {
        restTemplate = mock(RestTemplate.class);
        objectMapper = new ObjectMapper();
        duplicateChecker = new DuplicateChecker(
            restTemplate,
            new SolrResponseParser(objectMapper),
            new SolrQueryBuilder(),
            new RateLimiter(),
            new DuplicateReportWriter()
        );
        ReflectionTestUtils.setField(duplicateChecker, "solrUrl", "http://localhost/solr");
    }

    @AfterEach
    public void cleanup() throws IOException {
        // Clean up generated report files after tests
        Path reportsDir = Path.of("reports", "dubCheckReports");
        if (Files.exists(reportsDir)) {
            Files.walk(reportsDir)
                .filter(Files::isRegularFile)
                .forEach(path -> path.toFile().delete());
            Files.deleteIfExists(reportsDir);
        }
    }

    @Test
    public void testWriteReportWithDuplicates() throws Exception {
        Map<String, String> rec1 = new HashMap<>();
        rec1.put("sourceFileName", "test_file.xlsx");
        rec1.put("sourceRowNumber", "2");
        rec1.put("mods.title", "Title1");
        rec1.put("mods.author", "Author1");
        rec1.put("mods.yearIssued", "2020");
        rec1.put("mods.type", "Type1");
        rec1.put("duplicateType", "exact");
        rec1.put("duplicateIds", "id1, id2");
        rec1.put("duplicateQueryUrl", "http://example.com/query1");

        Map<String, String> rec2 = new HashMap<>();
        rec2.put("sourceFileName", "test_file.xlsx");
        rec2.put("sourceRowNumber", "3");
        rec2.put("mods.title", "Title2");
        rec2.put("mods.author", "Author2");
        rec2.put("mods.yearIssued", "2021");
        rec2.put("mods.type", "Type2");
        rec2.put("duplicateType", "fuzzy");
        rec2.put("duplicateIds", "id3, id4");
        rec2.put("duplicateQueryUrl", "http://example.com/query2");

        List<Map<String, String>> duplicates = List.of(rec1, rec2);
        String filename = "test_duplicates.xlsx";

        Path reportPath = duplicateChecker.writeReport(duplicates, filename);
        assertTrue(Files.exists(reportPath), "Report file should exist");

        // Try to open the Excel file to verify it is valid
        try (var workbook = WorkbookFactory.create(reportPath.toFile())) {
            assertEquals(1, workbook.getNumberOfSheets());
            var sheet = workbook.getSheetAt(0);
            assertEquals("Duplicates", sheet.getSheetName());
            // Check header row
            var headerRow = sheet.getRow(0);
            assertNotNull(headerRow);
            assertEquals("sourceFileName", headerRow.getCell(0).getStringCellValue());
            assertEquals("sourceRowNumber", headerRow.getCell(1).getStringCellValue());
            assertEquals("mods.title", headerRow.getCell(2).getStringCellValue());
            assertEquals("mods.author", headerRow.getCell(3).getStringCellValue());
            assertEquals("mods.yearIssued", headerRow.getCell(4).getStringCellValue());
            assertEquals("mods.type", headerRow.getCell(5).getStringCellValue());
            assertEquals("duplicateType", headerRow.getCell(6).getStringCellValue());
            assertEquals("duplicateIds", headerRow.getCell(7).getStringCellValue());
            assertEquals("duplicateQueryUrl", headerRow.getCell(8).getStringCellValue());
            // Check data rows
            var row1 = sheet.getRow(1);
            assertEquals("test_file.xlsx", row1.getCell(0).getStringCellValue());
            assertEquals("2", row1.getCell(1).getStringCellValue());
            assertEquals("Title1", row1.getCell(2).getStringCellValue());
            assertEquals("Author1", row1.getCell(3).getStringCellValue());
            assertEquals("exact", row1.getCell(6).getStringCellValue());
            assertEquals("id1, id2", row1.getCell(7).getStringCellValue());
            var row2 = sheet.getRow(2);
            assertEquals("test_file.xlsx", row2.getCell(0).getStringCellValue());
            assertEquals("3", row2.getCell(1).getStringCellValue());
            assertEquals("Title2", row2.getCell(2).getStringCellValue());
            assertEquals("Author2", row2.getCell(3).getStringCellValue());
            assertEquals("fuzzy", row2.getCell(6).getStringCellValue());
            assertEquals("id3, id4", row2.getCell(7).getStringCellValue());
        }
    }

    @Test
    public void testWriteReportWithNoDuplicates() throws Exception {
        List<Map<String, String>> duplicates = List.of();
        String filename = "test_no_duplicates.xlsx";

        Path reportPath = duplicateChecker.writeReport(duplicates, filename);
        assertTrue(Files.exists(reportPath), "Report file should exist");

        try (var workbook = WorkbookFactory.create(reportPath.toFile())) {
            var sheet = workbook.getSheetAt(0);
            var headerRow = sheet.getRow(0);
            assertEquals("Message", headerRow.getCell(0).getStringCellValue());
            var messageRow = sheet.getRow(1);
            assertEquals("No duplicates found", messageRow.getCell(0).getStringCellValue());
        }
    }

    @Test
    public void testCheckDuplicatesWithSimulatedSolrResponses() {
        Map<String, String> rec = new HashMap<>();
        rec.put("sourceFileName", "test.xlsx");
        rec.put("sourceRowNumber", "2");
        rec.put("mods.title", "Title");
        rec.put("mods.author", "Author");
        rec.put("mods.yearIssued", "2020");
        rec.put("mods.type", "Type");

        // Simulate Solr response with 1 record (record already exists in repository = duplicate)
        when(restTemplate.getForEntity(org.mockito.ArgumentMatchers.any(java.net.URI.class), eq(String.class)))
            .thenReturn(ResponseEntity.ok("{\"response\":{\"numFound\":1,\"docs\":[{\"id\":\"test1\"}]}}"));
        List<Map<String, String>> dups = duplicateChecker.checkDuplicates(List.of(rec));
        assertEquals(1, dups.size(), "Should detect duplicate when record already exists in repository");

        // Simulate Solr response with 2 records (duplicate)
        when(restTemplate.getForEntity(org.mockito.ArgumentMatchers.any(java.net.URI.class), eq(String.class)))
            .thenReturn(ResponseEntity.ok("{\"response\":{\"numFound\":2,\"docs\":[{\"id\":\"test1\"},{\"id\":\"test2\"}]}}"));
        dups = duplicateChecker.checkDuplicates(List.of(rec));
        assertEquals(1, dups.size());

        // Simulate Solr response with 0 records (no match for fuzzy)
        when(restTemplate.getForEntity(org.mockito.ArgumentMatchers.any(java.net.URI.class), eq(String.class)))
            .thenReturn(ResponseEntity.ok("{\"response\":{\"numFound\":0,\"docs\":[]}}"));
        dups = duplicateChecker.checkDuplicates(List.of(rec));
        assertTrue(dups.isEmpty());

        // Simulate network error
        when(restTemplate.getForEntity(org.mockito.ArgumentMatchers.any(java.net.URI.class), eq(String.class)))
            .thenThrow(new RestClientException("fail"));
        assertThrows(DuplicateCheckException.class,
            () -> duplicateChecker.checkDuplicates(List.of(rec)));
    }

    @Test
    public void testPerformanceLargeDataset() {
        // Reset mock to ensure clean state
        reset(restTemplate);
        
        // Create a large list of dummy records
        int largeSize = 1000;
        List<Map<String, String>> records = new java.util.ArrayList<>();
        for (int i = 0; i < largeSize; i++) {
            Map<String, String> rec = new HashMap<>();
            rec.put("sourceFileName", "large_test.xlsx");
            rec.put("sourceRowNumber", String.valueOf(i + 2));
            rec.put("mods.title", "Title" + i);
            rec.put("mods.author", "Author" + i);
            rec.put("mods.yearIssued", "2020");
            rec.put("mods.type", "Type");
            records.add(rec);
        }

        // Mock Solr response to always return 0 (no records in repository = no duplicates) for performance test
        when(restTemplate.getForEntity(org.mockito.ArgumentMatchers.any(java.net.URI.class), eq(String.class)))
            .thenReturn(ResponseEntity.ok("{\"response\":{\"numFound\":0,\"docs\":[]}}"));

        long start = System.currentTimeMillis();
        List<Map<String, String>> duplicates = duplicateChecker.checkDuplicates(records);
        long elapsed = System.currentTimeMillis() - start;

        assertTrue(duplicates.isEmpty(), "No duplicates expected when records don't exist in repository");
        LOGGER.info("Performance test for large dataset took {} ms", elapsed);
    }
}
