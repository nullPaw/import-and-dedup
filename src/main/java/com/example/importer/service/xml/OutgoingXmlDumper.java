package com.example.importer.service.xml;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class OutgoingXmlDumper {
    private static final Logger log = LoggerFactory.getLogger(OutgoingXmlDumper.class);

    public Path dump(String xmlBody) {
        try {
            Path xmlDump = Files.createTempFile("outgoing_xml_", ".xml");
            // write using explicit UTF-8 to avoid platform default charset issues
            Files.writeString(xmlDump, xmlBody, StandardCharsets.UTF_8, StandardOpenOption.TRUNCATE_EXISTING);
            log.debug("Outgoing XML written to: {}", xmlDump);
            return xmlDump;
        } catch (IOException | RuntimeException e) {
            // non-fatal: continue without file
            log.warn("Could not write outgoing XML to temp file: {}", e.getMessage());
            return null;
        }
    }
}
