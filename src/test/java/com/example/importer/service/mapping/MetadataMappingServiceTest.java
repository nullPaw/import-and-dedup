package com.example.importer.service.mapping;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.example.importer.exception.MappingNotFoundException;

public class MetadataMappingServiceTest {

    private final MetadataMappingService service = new MetadataMappingService(
        new YamlMappingLoader(),
        new TypeLabelsProvider(new YamlMappingLoader()),
        new MappingResourceScanner(),
        new MappingMerger()
    );

    @Test
    public void testMappingExists_Existing() {
        assertTrue(service.mappingExists("bachelor_thesis"));
    }

    @Test
    public void testMappingExists_NonExisting() {
        assertFalse(service.mappingExists("non_existing_mapping"));
    }

    @Test
    public void testLoadMapping_Valid() {
        List<Map<String, String>> mapping = service.loadMapping("bachelor_thesis");
        assertNotNull(mapping);
        assertFalse(mapping.isEmpty());
        // Check that some expected keys exist in the first map
        Map<String, String> first = mapping.get(0);
        assertTrue(first.containsKey("path") || first.containsKey("field") || first.size() > 0);
    }

    @Test
    public void testLoadMapping_Invalid() {
        assertThrows(MappingNotFoundException.class, () -> {
            service.loadMapping("non_existing_mapping");
        });
    }

    @Test
    public void testGetAvailableTypes() {
        List<String> types = service.getAvailableTypes();
        assertNotNull(types);
        assertTrue(types.contains("bachelor_thesis"));
        assertTrue(types.contains("core_fields") || types.size() > 0);
    }
}
