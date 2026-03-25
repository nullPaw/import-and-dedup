package com.example.importer.service.logging.parser;

import java.util.Map;

/**
 * Parses tokenized success/error log lines.
 */
public class TokenLogLineParser extends BaseLogLineParser implements LogLineParser {
    @Override
    public boolean parse(String line, Map<String, String> keyToUrlOrStatus) {
        if (line == null) {
            return false;
        }
        if (line.startsWith(SUCCESS_PREFIX)
                && line.contains(SOURCE_FILE_TOKEN)
                && line.contains(SOURCE_ROW_TOKEN)) {
            int idStart = line.indexOf("ID=") + 3;
            int idEnd = line.indexOf(" " + SOURCE_FILE_TOKEN);
            String objectId = (idEnd > idStart) ? line.substring(idStart, idEnd) : "UNKNOWN_ID";
            String fileName = extractTokenValue(line, SOURCE_FILE_TOKEN, SOURCE_ROW_DELIM);
            String rowNum = extractTokenValue(line, SOURCE_ROW_TOKEN, null);
            String objectUrl = OBJECT_URL_PREFIX + objectId;
            putStatus(keyToUrlOrStatus, fileName, rowNum, objectUrl);
            return true;
        }

        if (line.contains(SOURCE_FILE_TOKEN) && line.contains(SOURCE_ROW_TOKEN) && isErrorLine(line)) {
            String fileName = extractTokenValue(line, SOURCE_FILE_TOKEN, SOURCE_ROW_DELIM);
            String rowNum = extractTokenValue(line, SOURCE_ROW_TOKEN, null);
            putStatus(keyToUrlOrStatus, fileName, rowNum, IMPORT_FAILED_PREFIX + line);
            return true;
        }

        return false;
    }
}
