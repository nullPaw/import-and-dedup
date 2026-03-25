package com.example.importer.service.logging.parser;

import java.util.Map;

/**
 * Parses a single log line and updates the output map when matched.
 */
public interface LogLineParser {
    boolean parse(String line, Map<String, String> keyToUrlOrStatus);
}
