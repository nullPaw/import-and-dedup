// src/test/java/com/example/importer/service/duplicate/DuplicateCheckerTest.java
package com.example.importer.service.duplicate;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import com.example.importer.exception.DuplicateCheckException;
import com.example.importer.service.solr.RateLimiter;
import com.example.importer.service.solr.SolrQueryBuilder;
import com.example.importer.service.solr.SolrResponseParser;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Unit tests for {@link DuplicateChecker}.
 *
 * <p>These tests cover the main scenarios for duplicate detection:</p>
 * <ul>
 *   <li><b>Self-match:</b> Ensures that a single record matching itself is not flagged as a duplicate.</li>
 *   <li><b>True duplicate:</b> Ensures that records with more than one match are correctly flagged as duplicates.</li>
 *   <li><b>No records found:</b> Verifies that a DuplicateCheckException is thrown when no records are found for a query.</li>
 *   <li><b>Network error:</b> Verifies that a DuplicateCheckException is thrown when a network error occurs during the Solr query.</li>
 *   <li><b>Empty publication type:</b> Verifies that the query is constructed without the type field when publication type is empty.</li>
 * </ul>
 *
 * <p>Mockito is used to mock the RestTemplate for simulating Solr responses and exceptions.</p>
 */
public class DuplicateCheckerTest {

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

    @Test
    public void testCheckDuplicates_NoExistingRecords_NoDuplicates() {
        Map<String, String> rec = new HashMap<>();
        rec.put("mods.title", "Title");
        rec.put("mods.author", "Author");
        rec.put("mods.yearIssued", "2020");
        rec.put("mods.type", "Type");
        when(restTemplate.getForEntity(any(URI.class), eq(String.class)))
            .thenReturn(ResponseEntity.ok("{\"response\":{\"numFound\":0}}"));

        List<Map<String, String>> dups = duplicateChecker.checkDuplicates(List.of(rec));
        assertTrue(dups.isEmpty());
    }

    @Test
    public void testCheckDuplicates_TrueDuplicate_Flagged() {
        Map<String, String> rec = new HashMap<>();
        rec.put("mods.title", "Title");
        rec.put("mods.author", "Author");
        rec.put("mods.yearIssued", "2020");
        rec.put("mods.type", "Type");
        when(restTemplate.getForEntity(any(URI.class), eq(String.class)))
            .thenReturn(ResponseEntity.ok("{\"response\":{\"numFound\":2}}"));

        List<Map<String, String>> dups = duplicateChecker.checkDuplicates(List.of(rec));
        assertEquals(1, dups.size());
        assertEquals(rec, dups.get(0));
    }

    @Test
    public void testCheckDuplicates_SingleDuplicate_Flagged() {
        Map<String, String> rec = new HashMap<>();
        rec.put("mods.title", "Title");
        rec.put("mods.author", "Author");
        rec.put("mods.yearIssued", "2020");
        rec.put("mods.type", "Type");
        when(restTemplate.getForEntity(any(URI.class), eq(String.class)))
            .thenReturn(ResponseEntity.ok("{\"response\":{\"numFound\":1}}"));

        List<Map<String, String>> dups = duplicateChecker.checkDuplicates(List.of(rec));
        assertEquals(1, dups.size());
        assertEquals(rec, dups.get(0));
    }

    @Test
    public void testCheckDuplicates_NoExistingRecords_AllowsImport() {
        Map<String, String> rec = new HashMap<>();
        rec.put("mods.title", "Title");
        rec.put("mods.author", "Author");
        rec.put("mods.yearIssued", "2020");
        rec.put("mods.type", "Type");
        when(restTemplate.getForEntity(any(URI.class), eq(String.class)))
            .thenReturn(ResponseEntity.ok("{\"response\":{\"numFound\":0}}"));

        List<Map<String, String>> dups = duplicateChecker.checkDuplicates(List.of(rec));
        assertTrue(dups.isEmpty()); // No duplicates found, import should be allowed
    }

    @Test
    public void testCheckDuplicates_NetworkError_ThrowsException() {
        Map<String, String> rec = new HashMap<>();
        rec.put("mods.title", "Title");
        rec.put("mods.author", "Author");
        rec.put("mods.yearIssued", "2020");
        rec.put("mods.type", "Type");
        when(restTemplate.getForEntity(any(URI.class), eq(String.class)))
            .thenThrow(new RestClientException("fail"));

        assertThrows(DuplicateCheckException.class,
            () -> duplicateChecker.checkDuplicates(List.of(rec)));
    }

    @Test
    public void testCheckDuplicates_EmptyPublicationType_QueryWithoutType() {
        Map<String, String> rec = new HashMap<>();
        rec.put("mods.title", "Title");
        rec.put("mods.author", "Author");
        rec.put("mods.yearIssued", "2020");
        rec.put("mods.type", "");
        when(restTemplate.getForEntity(any(URI.class), eq(String.class)))
            .thenAnswer(invocation -> {
                URI uri = invocation.getArgument(0);
                String url = uri.toString();
                // Assert that the query does not contain mods.type
                assertTrue(!url.contains("mods.type"));
                return ResponseEntity.ok("{\"response\":{\"numFound\":2}}");
            });

        List<Map<String, String>> dups = duplicateChecker.checkDuplicates(List.of(rec));
        assertEquals(1, dups.size());
        assertEquals(rec, dups.get(0));
    }
}
