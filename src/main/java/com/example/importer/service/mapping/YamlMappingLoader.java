package com.example.importer.service.mapping;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.Yaml;

/**
 * Loads YAML mappings from the classpath and converts them into safe Java maps.
 */
@Service
public class YamlMappingLoader {
    public Map<String, Map<String, Object>> loadFields(String path) throws IOException {
        Map<String, Object> root = loadRequiredRoot(path);
        Object fieldsObj = root.get("fields");
        if (!(fieldsObj instanceof Map<?, ?>)) {
            return Collections.emptyMap();
        }

        Map<String, Object> fields = toStringObjectMap((Map<?, ?>) fieldsObj);
        Map<String, Map<String, Object>> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : fields.entrySet()) {
            if (entry.getValue() instanceof Map<?, ?> valueMap) {
                result.put(entry.getKey(), toStringObjectMap(valueMap));
            }
        }
        return result;
    }

    public Map<String, Object> loadTypeLabelsRoot() {
        try {
            ClassPathResource resource = new ClassPathResource("type-labels.yaml");
            if (!resource.exists()) {
                return Collections.emptyMap();
            }
            return loadRoot(resource);
        } catch (IOException e) {
            return Collections.emptyMap();
        }
    }

    public boolean mappingResourceExists(String path) {
        return new ClassPathResource(path).exists();
    }

    private Map<String, Object> loadRequiredRoot(String path) throws IOException {
        ClassPathResource resource = new ClassPathResource(path);
        return loadRoot(resource);
    }

    private Map<String, Object> loadRoot(ClassPathResource resource) throws IOException {
        Yaml yaml = new Yaml();
        try (InputStream in = resource.getInputStream()) {
            Object root = yaml.load(in);
            if (!(root instanceof Map<?, ?>)) {
                return Collections.emptyMap();
            }
            return toStringObjectMap((Map<?, ?>) root);
        }
    }

    private Map<String, Object> toStringObjectMap(Map<?, ?> input) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : input.entrySet()) {
            if (entry.getKey() != null) {
                result.put(entry.getKey().toString(), entry.getValue());
            }
        }
        return result;
    }
}
