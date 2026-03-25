package com.example.importer.cli;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.importer.service.duplicate.DuplicateChecker;
import com.example.importer.util.TypeNormalizationUtil;

public final class CliFlowSupport {
    private static final Logger LOGGER = LoggerFactory.getLogger(CliFlowSupport.class);

    private CliFlowSupport() {
    }

    public static void normalizePublicationType(List<Map<String, String>> records, String pubTypeKey, String pubTypeDefault) {
        TypeNormalizationUtil typeNormalizer = new TypeNormalizationUtil("type-normalization.yaml");
        for (Map<String, String> rec : records) {
            String pubTypeOrig = pubTypeKey == null
                ? rec.getOrDefault("mods.type", "")
                : rec.getOrDefault(pubTypeKey, pubTypeDefault);
            String normalized = typeNormalizer.normalize(pubTypeOrig);
            if (pubTypeKey != null) {
                rec.put(pubTypeKey, normalized);
            }
            rec.put("mods.type", normalized);
            LOGGER.debug("Dopo normalizzazione: mods.type='{}' per record titolo='{}' (row: {})",
                normalized,
                rec.getOrDefault("mods.title", ""),
                rec.getOrDefault("sourceRowNumber", "?"));
        }
    }

    public static Map<String, Path> writeDuplicateReport(List<Map<String, String>> duplicates,
                                                         List<Map<String, String>> records,
                                                         DuplicateChecker duplicateChecker) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
        String timestamp = LocalDateTime.now().format(formatter);
        String dupFilename = "duplicates_" + timestamp + ".xlsx";
        String nonDupFilename = "non_duplicates_" + timestamp + ".xlsx";
        Map<String, Path> result = new HashMap<>();
        try {
            Path reportPath = duplicateChecker.writeReport(duplicates, dupFilename);
            LOGGER.info("Report duplicati scritto in: {}", reportPath.toAbsolutePath());
            result.put("duplicates", reportPath);
        } catch (Exception e) {
            LOGGER.error("Errore nella scrittura del report duplicati: {}", e.getMessage(), e);
        }

        try {
            Set<String> dupKeys = new HashSet<>();
            for (Map<String, String> d : duplicates) {
                String key = d.getOrDefault("sourceFileName", "") + "|" + d.getOrDefault("sourceRowNumber", "");
                dupKeys.add(key);
            }
            List<Map<String, String>> nonDuplicates = new ArrayList<>();
            for (Map<String, String> r : records) {
                String key = r.getOrDefault("sourceFileName", "") + "|" + r.getOrDefault("sourceRowNumber", "");
                if (!dupKeys.contains(key)) {
                    nonDuplicates.add(r);
                }
            }
            Path nonDupPath = duplicateChecker.writeNonDuplicateReport(nonDuplicates, nonDupFilename);
            LOGGER.info("Report non-duplicati scritto in: {}", nonDupPath.toAbsolutePath());
            result.put("nonDuplicates", nonDupPath);
        } catch (Exception e) {
            LOGGER.error("Errore nella scrittura del report non-duplicati: {}", e.getMessage(), e);
        }
        return result;
    }
}
