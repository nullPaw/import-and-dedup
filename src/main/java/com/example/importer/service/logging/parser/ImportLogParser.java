package com.example.importer.service.logging.parser;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Parses import log lines and maps sourceFileName|sourceRowNumber keys to URLs or status strings.
 */
public class ImportLogParser {
    private static final Logger logger = LoggerFactory.getLogger(ImportLogParser.class);

    public Map<String, String> parse(List<String> logLines) {
        Map<String, String> keyToUrlOrStatus = new HashMap<>();
        if (logLines == null) {
            return keyToUrlOrStatus;
        }

        for (String line : logLines) {
            try {
                if (line.startsWith("SUCCESS: ID=")) {
                    parseSuccessLine(line, keyToUrlOrStatus);
                } else if (line.startsWith("SKIPPED:")) {
                    parseSkippedLine(line, keyToUrlOrStatus);
                } else if (line.contains("sourceFileName=") && line.contains("sourceRowNumber=") &&
                        (line.startsWith("ERROR") || line.startsWith("SERVER ERROR") || line.startsWith("CLIENT ERROR") || line.contains("Error writing to log"))) {
                    String fileName = extractTokenValue(line, "sourceFileName=", " sourceRowNumber=");
                    String rowNum = extractTokenValue(line, "sourceRowNumber=", null);
                    if (fileName != null && rowNum != null) {
                        keyToUrlOrStatus.put(fileName + "|" + rowNum, "IMPORT_FAILED: " + line);
                    }
                } else if (line.contains(" for record ") &&
                        (line.startsWith("ERROR") || line.startsWith("SERVER ERROR") || line.startsWith("CLIENT ERROR") || line.contains("Error writing to log"))) {
                    parseLegacyErrorLine(line, keyToUrlOrStatus);
                }
            } catch (Exception e) {
                // ignore parsing errors for individual log lines
                logger.debug("Could not parse log line for report enrichment: {}", line);
            }
        }

        return keyToUrlOrStatus;
    }

    private void parseSuccessLine(String line, Map<String, String> keyToUrlOrStatus) {
        String objectId;
        String fileName;
        String rowNum;

        if (line.contains("sourceFileName=") && line.contains("sourceRowNumber=")) {
            // Format: "SUCCESS: ID=<id> sourceFileName=<file> sourceRowNumber=<row>"
            int idStart = line.indexOf("ID=") + 3;
            int idEnd = line.indexOf(" sourceFileName=");
            objectId = (idEnd > idStart) ? line.substring(idStart, idEnd) : "UNKNOWN_ID";
            fileName = extractTokenValue(line, "sourceFileName=", " sourceRowNumber=");
            rowNum = extractTokenValue(line, "sourceRowNumber=", null);
        } else {
            // Legacy format: "SUCCESS: ID=<id> for record {key1=val1, key2=val2, ...}"
            int idStart = line.indexOf("ID=") + 3;
            int idEnd = line.indexOf(" for record");
            objectId = idEnd > idStart ? line.substring(idStart, idEnd) : "UNKNOWN_ID";
            String recPart = idEnd > -1 && idEnd + 12 < line.length()
                ? line.substring(idEnd + 12)
                : ""; // skip " for record "
            fileName = extractValueFromMapString(recPart, "sourceFileName");
            rowNum = extractValueFromMapString(recPart, "sourceRowNumber");
        }

        if (fileName == null || rowNum == null) {
            return;
        }

        String objectUrl = "https://reposis-test.gbv.de/phtg/receive/" + objectId;
        keyToUrlOrStatus.put(fileName + "|" + rowNum, objectUrl);
    }

    private void parseSkippedLine(String line, Map<String, String> keyToUrlOrStatus) {
        // Format written by ImportService: "SKIPPED: <file> row=<row> reason=<reason>"
        int afterPrefix = "SKIPPED: ".length();
        int rowIdx = line.indexOf(" row=", afterPrefix);
        if (rowIdx > afterPrefix) {
            String fileName = line.substring(afterPrefix, rowIdx).trim();
            int reasonIdx = line.indexOf(" reason=", rowIdx);
            String rowNum = reasonIdx > rowIdx ? line.substring(rowIdx + 5, reasonIdx).trim() : line.substring(rowIdx + 5).trim();
            String reason = reasonIdx > rowIdx ? line.substring(reasonIdx + 8).trim() : "SKIPPED";
            keyToUrlOrStatus.put(fileName + "|" + rowNum, "SKIPPED: " + reason);
        }
    }

    private void parseLegacyErrorLine(String line, Map<String, String> keyToUrlOrStatus) {
        // Legacy error format: "<message> for record {..}"
        int recIdx = line.indexOf(" for record ");
        String recPart = recIdx > -1 && recIdx + 12 < line.length() ? line.substring(recIdx + 12) : "";
        String fileName = extractValueFromMapString(recPart, "sourceFileName");
        String rowNum = extractValueFromMapString(recPart, "sourceRowNumber");
        if (fileName != null && rowNum != null) {
            keyToUrlOrStatus.put(fileName + "|" + rowNum, "IMPORT_FAILED: " + line);
        }
    }

    /**
     * Helper that parses a Map.toString() like "{k1=v1, k2=v2}" and extracts the value for a given key.
     * Returns null if the key is not present.
     */
    private String extractValueFromMapString(String mapString, String key) {
        if (mapString == null || key == null) return null;
        // remove surrounding braces if present
        String s = mapString.trim();
        if (s.startsWith("{" ) && s.endsWith("}")) {
            s = s.substring(1, s.length() - 1);
        }
        // split on comma followed by space (Map.toString uses ", ")
        String[] parts = s.split(", ");
        for (String p : parts) {
            int eq = p.indexOf('=');
            if (eq <= 0) continue;
            String k = p.substring(0, eq).trim();
            String v = p.substring(eq + 1).trim();
            if (k.equals(key)) {
                // strip surrounding quotes if present
                if (v.startsWith("\"") && v.endsWith("\"")) {
                    v = v.substring(1, v.length() - 1);
                }
                return v;
            }
        }
        return null;
    }

    private String extractTokenValue(String line, String token, String untilToken) {
        if (line == null || token == null) return null;
        int start = line.indexOf(token);
        if (start < 0) return null;
        start += token.length();
        int end = untilToken != null ? line.indexOf(untilToken, start) : -1;
        String value = (end > start) ? line.substring(start, end) : line.substring(start);
        return value.trim();
    }
}
