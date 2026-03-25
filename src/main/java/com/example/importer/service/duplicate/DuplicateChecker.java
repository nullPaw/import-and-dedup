package com.example.importer.service.duplicate;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import com.example.importer.exception.DuplicateCheckException;
import com.example.importer.service.solr.RateLimiter;
import com.example.importer.service.solr.SolrQueryBuilder;
import com.example.importer.service.solr.SolrResponseParser;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Component responsible for checking potential duplicate records in the repository by querying Solr.
 *
 * This class performs duplicate detection by querying a Solr server using key metadata fields:
 * title, author, yearIssued, and publication type. It flags records as duplicates if matches are found,
 * if no records are found for a query, it logs info and continues.
 *
 * Additionally, this component can generate an Excel report listing all detected duplicates.
 * If no duplicates are found, the report contains a message indicating this.
 *
 * Usage:
 *   Use {@link #checkDuplicates(List)} to check a list of metadata records for duplicates.
 *   Use {@link #writeReport(List, String)} to generate an Excel report of duplicates found.
 */
@Component
public class DuplicateChecker {

    // Logger for logging information, warnings, and errors during duplicate checking.
    // Logger can be used throughout the class to write log messages at various levels (info, debug, error).
    private static final Logger logger = LoggerFactory.getLogger(DuplicateChecker.class);

    // Solr configuration from application.properties
    @Value("${solr.server.url}")
    private String solrUrl;

    // Constructor injection of dependencies:
    // RestTemplate is used to make HTTP requests to the Solr server.
    // SolrResponseParser parses JSON responses from Solr.
    // SolrQueryBuilder builds Solr query strings.
    // RateLimiter throttles outbound Solr calls.
    // DuplicateReportWriter writes Excel reports.
    private final RestTemplate restTemplate;
    private final SolrResponseParser responseParser;
    private final SolrQueryBuilder queryBuilder;
    private final RateLimiter rateLimiter;
    private final DuplicateReportWriter reportWriter;

    public DuplicateChecker(RestTemplate restTemplate,
                            SolrResponseParser responseParser,
                            SolrQueryBuilder queryBuilder,
                            RateLimiter rateLimiter,
                            DuplicateReportWriter reportWriter) {
        // Assigning the injected dependencies to the class fields.
        // This allows the DuplicateChecker to use RestTemplate for making HTTP requests and parse JSON responses with SolrResponseParser
        this.restTemplate = restTemplate;
        this.responseParser = responseParser;
        this.queryBuilder = queryBuilder;
        this.rateLimiter = rateLimiter;
        this.reportWriter = reportWriter;
    }

    /**
     * Checks for duplicates by querying Solr for each record.
     * 
     * Builds Solr query using mods.title, mods.author, mods.yearIssued, and mods.type fields.
     * Flags as duplicate only if matches,
     * logs and continues if no records are found.
     * 
     * @param records list of metadata records to check
     * @return list of records flagged as duplicates
     * @throws DuplicateCheckException when an error occurs during Solr query
     */
    public List<Map<String, String>> checkDuplicates(List<Map<String, String>> records) {
        long start = System.currentTimeMillis();
        logger.info("Starting duplicate check for {} records", records == null ? 0 : records.size());
        if (records == null || records.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        // Try Block to handle potential IO and REST errors
        try {
            // List to hold records that are flagged as duplicates
            List<Map<String, String>> duplicates = new java.util.ArrayList<>();
            java.util.Set<String> duplicateKeys = new java.util.HashSet<>();
            // Iterate over each record in the provided list
            for (Map<String, String> rec : records) {
                // Extract normalized fields provided by parser
                // Use MODS field names that are actually populated by ExcelMetadataImporter
                String title      = rec.getOrDefault("mods.title", "").trim();
                String author     = rec.getOrDefault("mods.author", "").trim();
                String yearIssued = rec.getOrDefault("mods.yearIssued", "").trim();
                String type       = rec.getOrDefault("mods.type", "").trim();
                logger.info("DEBUG: mods.type='{}' per record titolo='{}' (row: {})", type, title, rec.getOrDefault("sourceRowNumber", "?"));

                // Process multi-value author field - build individual author queries
                List<String> authors = parseAuthors(author);

                // Only for debugging purposes, log the extracted values
                // This log statement helps in understanding what values are being used for the Solr query
                logger.debug("Extracted values - title: '{}', authors: '{}', yearIssued: '{}', type: '{}'", 
                             title, authors, yearIssued, type);

                // Build Solr query with individual author searches
                String exactQ = queryBuilder.buildExactQuery(title, authors, yearIssued, type);

                URI exactUri = queryBuilder.buildQueryUri(solrUrl, exactQ);

                logger.debug("Built exact Solr URI: {}", exactUri);
                rec.put("duplicateQueryUrl", exactUri.toString());

                // Apply rate limiting delay to avoid 403 FORBIDDEN from Solr server
                rateLimiter.await();

                ResponseEntity<String> exactResp = restTemplate.getForEntity(exactUri, String.class);
                if (exactResp == null || exactResp.getBody() == null) {
                    throw new DuplicateCheckException("Failed to get response from Solr for exact query: " + exactQ);
                }
                JsonNode exactRoot = responseParser.parseResponse(exactResp.getBody());
                int exactNumFound = responseParser.getNumFound(exactRoot);
                logger.debug("Solr returned numFound={} for exact query {}", exactNumFound, exactQ);

                if (exactNumFound > 0) {
                    applyDuplicateResult(rec, "exact", exactQ, exactRoot, duplicates, duplicateKeys);
                    // Exact matches take priority; skip fuzzy matching for this record
                    continue;
                } else {
                    logger.debug("No exact duplicates found for query: {}", exactQ);
                }

                // if no exact match is found, try fuzzy search
                String fuzzyQ = queryBuilder.buildFuzzyQuery(title, authors, yearIssued);

                // Skip fuzzy search if no valid words remain
                if (fuzzyQ == null) {
                    logger.debug("No valid words for fuzzy search, skipping fuzzy check for record: {}", title);
                    continue;
                }

                URI fuzzyUri = queryBuilder.buildQueryUri(solrUrl, fuzzyQ);

                logger.debug("Built fuzzy Solr URI: {}", fuzzyUri);
                rec.put("duplicateQueryUrl", fuzzyUri.toString());

                // Apply rate limiting delay to avoid 403 FORBIDDEN from Solr server
                rateLimiter.await();

                ResponseEntity<String> fuzzyResp = restTemplate.getForEntity(fuzzyUri, String.class);
                if (fuzzyResp == null || fuzzyResp.getBody() == null) {
                    throw new DuplicateCheckException("Failed to get response from Solr for fuzzy query: " + fuzzyQ);
                }
                JsonNode fuzzyRoot = responseParser.parseResponse(fuzzyResp.getBody());
                int fuzzyNumFound = responseParser.getNumFound(fuzzyRoot);
                logger.debug("Solr returned numFound={} for fuzzy query {}", fuzzyNumFound, fuzzyQ);

                if (fuzzyNumFound > 0) {
                    applyDuplicateResult(rec, "fuzzy", fuzzyQ, fuzzyRoot, duplicates, duplicateKeys);
                } else {
                    logger.debug("No fuzzy duplicates found for query: {}", fuzzyQ);
                }
            }

            long elapsed = System.currentTimeMillis() - start;
            logger.info("Duplicate check completed in {} ms, found {} duplicates", elapsed, duplicates.size());
            return duplicates;
        } catch (IOException | RestClientException e) {
            throw new DuplicateCheckException("Error during duplicate check via Solr", e);
        }
    }

    private String buildDuplicateKey(Map<String, String> rec) {
        String file = rec.getOrDefault("sourceFilePath", rec.getOrDefault("sourceFileName", ""));
        String row = rec.getOrDefault("sourceRowNumber", "");
        return file + "|" + row;
    }

    private void applyDuplicateResult(Map<String, String> rec,
                                      String duplicateType,
                                      String query,
                                      JsonNode root,
                                      List<Map<String, String>> duplicates,
                                      Set<String> duplicateKeys) {
        rec.put("duplicateType", duplicateType);

        List<String> duplicateIds = responseParser.getDuplicateIds(root);
        rec.put("duplicateIds", String.join(", ", duplicateIds));

        String dupKey = buildDuplicateKey(rec);
        if (duplicateKeys.add(dupKey)) {
            duplicates.add(rec);
            logger.info("{} duplicate found for query: {}, IDs: {}", duplicateType, query, duplicateIds);
        } else {
            logger.debug("Skipping duplicate report entry for key {} ({})", dupKey, duplicateType);
        }
    }

    private List<String> parseAuthors(String author) {
        List<String> authors = new ArrayList<>();
        if (author == null || author.isBlank()) {
            return authors;
        }
        if (author.contains(";")) {
            for (String auth : author.split(";")) {
                String cleanAuth = auth.trim();
                if (!cleanAuth.isEmpty()) {
                    authors.add(cleanAuth);
                }
            }
        } else {
            authors.add(author.trim());
        }
        return authors;
    }

    /**
     * Writes the duplicate records to an Excel file.
     * Always generates a report: if no duplicates are found, the report contains a message row.
     * @param duplicates list of duplicate records to write
     * @param filename   the name of the Excel file to create
     * @return Path to the created Excel file
     * @throws DuplicateCheckException if an error occurs during file writing
     */
    public Path writeReport(List<Map<String, String>> duplicates, String filename) {
        return reportWriter.writeDuplicates(duplicates, filename);
    }

    /**
     * Writes a list of non-duplicate records to an Excel file.
     * This mirrors {@link #writeReport(List, String)} but uses a different sheet name
     * and a slightly different message when the list is empty.
     * @param records list of non-duplicate records to write
     * @param filename the name of the Excel file to create
     * @return Path to the created Excel file
     * @throws DuplicateCheckException if an error occurs during file writing
     */
    public Path writeNonDuplicateReport(List<Map<String, String>> records, String filename) {
        return reportWriter.writeNonDuplicates(records, filename);
    }
}
