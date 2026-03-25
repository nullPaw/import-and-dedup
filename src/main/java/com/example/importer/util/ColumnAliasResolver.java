package com.example.importer.util;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.yaml.snakeyaml.Yaml;

/**
 * Utility class for resolving column name aliases to canonical names.
 * 
 * This class loads a YAML file containing mappings from alternative column names
 * (e.g., "Author", "title", "year") to the canonical names used in mapping files
 * (e.g., "Autor", "Titel", "Jahr"). All lookups are case-insensitive.
 * 
 * Usage:
 *   ColumnAliasResolver resolver = new ColumnAliasResolver("column-aliases.yaml");
 *   String canonical = resolver.resolve("Author"); // returns "Autor"
 */
public class ColumnAliasResolver {
    private static final Logger LOGGER = LoggerFactory.getLogger(ColumnAliasResolver.class);

    private final Map<String, String> aliasMap;

    /**
     * Constructs a resolver by loading aliases from the specified YAML resource.
     * If the file is missing or malformed, an empty alias map is used.
     *
     * @param yamlResourcePath path to the YAML file in classpath (e.g., "column-aliases.yaml")
     */
    public ColumnAliasResolver(String yamlResourcePath) {
        this.aliasMap = loadAliases(yamlResourcePath);
    }

    /**
     * Resolves a column name to its canonical form using the alias map.
     * If no alias is found, returns the original name.
     * All comparisons are case-insensitive and trimmed.
     *
     * @param columnName the column name to resolve (e.g., "Author", "TITLE")
     * @return the canonical column name (e.g., "Autor", "Titel")
     */
    public String resolve(String columnName) {
        if (columnName == null) {
            return null;
        }
        String normalized = columnName.toLowerCase().trim();
        return aliasMap.getOrDefault(normalized, columnName);
    }

    /**
     * Loads aliases from the specified YAML resource file.
     * The YAML file should be a flat map of string keys to string values.
     *
     * @param yamlResourcePath path to the YAML file in classpath
     * @return a map of normalized (lowercase, trimmed) aliases to canonical names
     */
    private Map<String, String> loadAliases(String yamlResourcePath) {
        Map<String, String> aliases = new HashMap<>();
        try {
            ClassPathResource resource = new ClassPathResource(yamlResourcePath);
            if (!resource.exists()) {
                return aliases; // Empty map if file doesn't exist
            }
            
            Yaml yaml = new Yaml();
            try (InputStream in = resource.getInputStream()) {
                Object root = yaml.load(in);
                if (root instanceof Map<?, ?>) {
                    Map<?, ?> rawMap = (Map<?, ?>) root;
                    for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                        if (entry.getKey() != null && entry.getValue() != null) {
                            String key = entry.getKey().toString().toLowerCase().trim();
                            String value = entry.getValue().toString();
                            aliases.put(key, value);
                        }
                    }
                }
            }
        } catch (IOException | ClassCastException e) {
            // If loading fails, return empty map (no aliases)
            LOGGER.warn("Could not load column aliases from {}: {}", yamlResourcePath, e.getMessage(), e);
        }
        return aliases;
    }
}
