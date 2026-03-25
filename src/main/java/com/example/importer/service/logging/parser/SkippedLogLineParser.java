package com.example.importer.service.logging.parser;

import java.util.Map;

/**
 * Parses skipped validation log lines.
 */
public class SkippedLogLineParser extends BaseLogLineParser implements LogLineParser {
    @Override
    public boolean parse(String line, Map<String, String> keyToUrlOrStatus) {
        if (line == null || !line.startsWith(SKIPPED_PREFIX)) {
            return false;
        }
        int afterPrefix = (SKIPPED_PREFIX + " ").length();
        int rowIdx = line.indexOf(" row=", afterPrefix);
        if (rowIdx > afterPrefix) {
            String fileName = line.substring(afterPrefix, rowIdx).trim();
            int reasonIdx = line.indexOf(" reason=", rowIdx);
            String rowNum = reasonIdx > rowIdx ? line.substring(rowIdx + 5, reasonIdx).trim() : line.substring(rowIdx + 5).trim();
            String reason = reasonIdx > rowIdx ? line.substring(reasonIdx + 8).trim() : "SKIPPED";
            putStatus(keyToUrlOrStatus, fileName, rowNum, SKIPPED_PREFIX + " " + reason);
        }
        return true;
    }
}
