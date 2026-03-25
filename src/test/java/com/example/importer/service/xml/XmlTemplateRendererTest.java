package com.example.importer.service.xml;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

class XmlTemplateRendererTest {

    @Test
    void buildXmlUsesDefaultConfiguredTemplateValues() {
        XmlTemplateRenderer renderer = new XmlTemplateRenderer();

        String xml = renderer.buildXml(Map.of(
            "mods.title", "Configured Title",
            "mods.genre", "article",
            "dateIssued", "2026"
        ));

        assertTrue(xml.contains("ID=\"phtg_mods_00000000\""));
        assertTrue(xml.contains("authorityURI=\"https://publikationsserver.phtg.ch/classifications/mir_genres\""));
        assertTrue(xml.contains("valueURI=\"https://publikationsserver.phtg.ch/classifications/mir_genres#article\""));
    }

    @Test
    void buildXmlUsesConfiguredTemplateValues() {
        XmlTemplateRenderer renderer = new XmlTemplateRenderer(
            "custom_mods_id_1",
            "https://example.org/classifications/genres",
            "https://example.org/classifications/genres#"
        );

        String xml = renderer.buildXml(Map.of(
            "mods.title", "Configured Title",
            "mods.genre", "thesis",
            "dateIssued", "2026"
        ));

        assertTrue(xml.contains("ID=\"custom_mods_id_1\""));
        assertTrue(xml.contains("authorityURI=\"https://example.org/classifications/genres\""));
        assertTrue(xml.contains("valueURI=\"https://example.org/classifications/genres#thesis\""));
    }
}