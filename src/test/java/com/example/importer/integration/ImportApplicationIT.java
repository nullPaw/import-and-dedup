package com.example.importer.integration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

import com.example.importer.service.duplicate.DuplicateCheckService;
import com.example.importer.service.duplicate.DuplicateChecker;
import com.example.importer.service.excel.ExcelMetadataImporter;
import com.example.importer.service.excel.ExcelReportExporter;
import com.example.importer.service.importflow.ImportService;
import com.example.importer.service.mapping.MetadataMappingService;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration test for CLI functionality of ImportApplication.
 * Tests the CommandLineRunner bean creation and basic functionality.
 */
@SpringBootTest
@TestPropertySource(properties = {"app.cli.enabled=false"})
public class ImportApplicationIT {

    @Autowired
    private ApplicationContext applicationContext;

    @Mock
    private ImportService importService;
    
    @Mock
    private MetadataMappingService mappingService;
    
    @Mock
    private DuplicateCheckService duplicateCheckService;
    
    @Mock
    private ExcelMetadataImporter excelMetadataImporter;
    
    @Mock
    private DuplicateChecker duplicateChecker;
    
    @Mock
    private ExcelReportExporter excelReportExporter;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void testCommandLineRunnerBeanIsNotCreatedWhenCLIDisabled() {
        // Given/When - CLI is disabled via @TestPropertySource
        boolean hasRunner = applicationContext.containsBean("runner");

        // Then
        assertFalse(hasRunner, "CommandLineRunner bean should NOT be created when app.cli.enabled=false");
    }

    @Test
    void testCommandLineRunnerBeanNotExistsWhenDisabled() {
        // Given/When
        boolean hasRunner = applicationContext.containsBean("runner");

        // Then
        assertFalse(hasRunner, "Runner bean should NOT exist when CLI is disabled");
    }

    @Test
    void testApplicationContextLoads() {
        // Given/When/Then
        assertNotNull(applicationContext, "Application context should load successfully");
    }
}
