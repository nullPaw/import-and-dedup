package com.example.importer.service.logging.parser;

import java.util.Map;

/**
 * Shared parsing helpers and constants for log line parsers.
 */
public abstract class BaseLogLineParser {
    protected static final String SUCCESS_PREFIX = "SUCCESS: ID=";
    protected static final String SKIPPED_PREFIX = "SKIPPED:";
    protected static final String SOURCE_FILE_TOKEN = "sourceFileName=";
    protected static final String SOURCE_ROW_TOKEN = "sourceRowNumber=";
    protected static final String SOURCE_ROW_DELIM = " sourceRowNumber=";
    protected static final String ERROR_WRITING = "Error writing to log";
    protected static final String ERROR_PREFIX = "ERROR";
    protected static final String SERVER_ERROR_PREFIX = "SERVER ERROR";
    protected static final String CLIENT_ERROR_PREFIX = "CLIENT ERROR";
    protected static final String LEGACY_RECORD_MARKER = " for record ";
    protected static final String OBJECT_URL_PREFIX = "https://reposis-test.gbv.de/phtg/receive/";
    protected static final String IMPORT_FAILED_PREFIX = "IMPORT_FAILED: ";

    protected boolean isErrorLine(String line) {
        return line.startsWith(ERROR_PREFIX)
            || line.startsWith(SERVER_ERROR_PREFIX)
            || line.startsWith(CLIENT_ERROR_PREFIX)
            || line.contains(ERROR_WRITING);
    }

    protected void putStatus(Map<String, String> keyToUrlOrStatus, String fileName, String rowNum, String status) {
        if (fileName == null || rowNum == null || status == null) {
            return;
        }
        keyToUrlOrStatus.put(fileName + "|" + rowNum, status);
    }

    /**
     * Helper that parses a Map.toString() like "{k1=v1, k2=v2}" and extracts the value for a given key.
     */
    protected String extractValueFromMapString(String mapString, String key) {
        if (mapString == null || key == null) {
            return null;
        }
        String s = mapString.trim();
        if (s.startsWith("{" ) && s.endsWith("}")) {
            s = s.substring(1, s.length() - 1);
        }
        String[] parts = s.split(", ");
        for (String p : parts) {
            int eq = p.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String k = p.substring(0, eq).trim();
            String v = p.substring(eq + 1).trim();
            if (k.equals(key)) {
                if (v.startsWith("\"") && v.endsWith("\"")) {
                    v = v.substring(1, v.length() - 1);
                }
                return v;
            }
        }
        return null;
    }

    protected String extractTokenValue(String line, String token, String untilToken) {
        if (line == null || token == null) {
            return null;
        }
        int start = line.indexOf(token);
        if (start < 0) {
            return null;
        }
        start += token.length();
        int end = untilToken != null ? line.indexOf(untilToken, start) : -1;
        String value = (end > start) ? line.substring(start, end) : line.substring(start);
        return value.trim();
    }
}
