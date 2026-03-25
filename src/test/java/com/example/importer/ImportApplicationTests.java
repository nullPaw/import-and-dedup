package com.example.importer;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(classes = ImportApplication.class, 
                webEnvironment = SpringBootTest.WebEnvironment.NONE,
                properties = {"app.cli.enabled=false"})
@ActiveProfiles("test")
class ImportApplicationTests {

    @Test
    void contextLoads() {
        // Simply verifies that Spring context starts without errors.
        // The application's CommandLineRunner is prevented from executing
        // during test execution to avoid interactive prompts.
    }
}
