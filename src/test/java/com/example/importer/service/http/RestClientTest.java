package com.example.importer.service.http;

import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.importer.exception.ImportFailedException;
import com.example.importer.service.xml.XmlTemplateRenderer;
import com.example.importer.service.xml.XmlValidator;

public class RestClientTest {

    private RestClient restClient;

    @BeforeEach
    public void setup() {
        restClient = new RestClient(
            new org.springframework.web.client.RestTemplate(),
            new XmlTemplateRenderer(),
            new XmlValidator()
        );
    }

    @Test
    public void testImportRecords_EmptyRecords() throws Exception {
        // Test with empty records - should create log file without HTTP calls
        List<Map<String, String>> records = Collections.emptyList();

        Path logFile = restClient.importRecords(records, "user", "pass");

        assertNotNull(logFile);
        assertTrue(logFile.toString().contains("import_log_"));
        
        // Note: Since we can't mock RestTemplate easily, this test will create a real log file
        // In a production environment, RestClient should be refactored to accept RestTemplate as dependency
    }

    @Test
    public void testImportRecords_WithRecords() throws Exception {
        // Test with records - this will attempt real HTTP calls
        // In a proper unit test setup, this should be mocked
        List<Map<String, String>> records = Collections.singletonList(
            Map.of("title", "Test Record", "author", "Test Author")
        );

        try {
            Path logFile = restClient.importRecords(records, "invalid_user", "invalid_pass");
            
            // If it doesn't throw an exception, check that log file was created
            assertNotNull(logFile);
            assertTrue(logFile.toString().contains("import_log_"));
        } catch (ImportFailedException e) {
            // Expected behavior for invalid credentials
            assertTrue(e.getMessage().contains("CLIENT ERROR"));
        }
    }
}
