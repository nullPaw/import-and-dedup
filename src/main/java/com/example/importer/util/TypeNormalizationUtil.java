package com.example.importer.util;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.yaml.snakeyaml.Yaml;

public class TypeNormalizationUtil {
    private static final Logger LOGGER = LoggerFactory.getLogger(TypeNormalizationUtil.class);

    private final Map<String, String> normalizationMap;


    public TypeNormalizationUtil(String yamlResourcePath) {
        normalizationMap = new HashMap<>();
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(yamlResourcePath)) {
            if (in != null) {
                Yaml yaml = new Yaml();
                Map<String, Object> loaded = yaml.load(in);
                if (loaded != null) {
                    for (Map.Entry<String, Object> entry : loaded.entrySet()) {
                        String keyNorm = normalizeKey(entry.getKey());
                        normalizationMap.put(keyNorm, String.valueOf(entry.getValue()));
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to load type normalization YAML: " + e.getMessage(), e);
        }
    }

    // Normalizza chiavi: lowercase, trim e rimuove tutti gli spazi
    private String normalizeKey(String key) {
        if (key == null) return "";
        return key.trim().toLowerCase().replaceAll("\\s+", "");
    }

    /**
     * Restituisce il valore normalizzato se presente, altrimenti il valore originale.
     */
    public String normalize(String original) {
        if (original == null) return null;
        String norm = normalizeKey(original);
        boolean found = normalizationMap.containsKey(norm);
        LOGGER.debug("Normalization lookup: chiave cercata='{}' trovata={}", norm, found);
        return normalizationMap.getOrDefault(norm, original.trim());
    }
}
