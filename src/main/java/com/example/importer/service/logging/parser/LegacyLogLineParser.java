package com.example.importer.service.logging.parser;

import java.util.Map;

/**
 * Parses legacy success/error log lines.
 */
public class LegacyLogLineParser extends BaseLogLineParser implements LogLineParser {
    @Override
    public boolean parse(String line, Map<String, String> keyToUrlOrStatus) {
        if (line == null) {
            return false;
        }
        if (line.startsWith(SUCCESS_PREFIX) && line.contains(LEGACY_RECORD_MARKER)) {
            int idStart = line.indexOf("ID=") + 3;
            int idEnd = line.indexOf(LEGACY_RECORD_MARKER);
            String objectId = idEnd > idStart ? line.substring(idStart, idEnd) : "UNKNOWN_ID";
            String recPart = idEnd > -1 && idEnd + 12 < line.length()
                ? line.substring(idEnd + 12)
                : "";
            String fileName = extractValueFromMapString(recPart, "sourceFileName");
            String rowNum = extractValueFromMapString(recPart, "sourceRowNumber");
            String objectUrl = OBJECT_URL_PREFIX + objectId;
            putStatus(keyToUrlOrStatus, fileName, rowNum, objectUrl);
            return true;
        }

        if (line.contains(LEGACY_RECORD_MARKER) && isErrorLine(line)) {
            int recIdx = line.indexOf(LEGACY_RECORD_MARKER);
            String recPart = recIdx > -1 && recIdx + 12 < line.length() ? line.substring(recIdx + 12) : "";
            String fileName = extractValueFromMapString(recPart, "sourceFileName");
            String rowNum = extractValueFromMapString(recPart, "sourceRowNumber");
            putStatus(keyToUrlOrStatus, fileName, rowNum, IMPORT_FAILED_PREFIX + line);
            return true;
        }

        return false;
    }
}
