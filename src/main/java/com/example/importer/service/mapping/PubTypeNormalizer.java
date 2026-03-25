package com.example.importer.service.mapping;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

/**
 * Applies normalized publication types to records.
 */
@Service
public class PubTypeNormalizer {
    private static final String TYPE_NORMALIZATION_YAML = "type-normalization.yaml";
    private static final String MODS_TYPE = "mods.type";
    private static final String MODS_GENRE = "mods.genre";

    public void applyNormalizedPubType(List<Map<String, String>> records, String pubType) {
        if (pubType != null && !pubType.isBlank()) {
            com.example.importer.util.TypeNormalizationUtil typeNormalizer =
                new com.example.importer.util.TypeNormalizationUtil(TYPE_NORMALIZATION_YAML);
            String normalizedPubType = typeNormalizer.normalize(pubType);
            for (Map<String, String> rec : records) {
                rec.put(MODS_TYPE, normalizedPubType);
                rec.put(MODS_GENRE, normalizedPubType);
            }
        }
    }
}
