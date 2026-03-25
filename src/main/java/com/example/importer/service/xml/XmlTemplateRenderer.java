package com.example.importer.service.xml;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.example.importer.exception.ImportFailedException;

@Component
public class XmlTemplateRenderer {
    private static final Logger log = LoggerFactory.getLogger(XmlTemplateRenderer.class);
    private static final String DEFAULT_TEMPLATE_OBJECT_ID = "phtg_mods_00000000";
    private static final String DEFAULT_GENRE_AUTHORITY_URI = "https://publikationsserver.phtg.ch/classifications/mir_genres";
    private static final String DEFAULT_GENRE_VALUE_URI_PREFIX = "https://publikationsserver.phtg.ch/classifications/mir_genres#";

    private volatile String templateCache;
    private final String templateObjectId;
    private final String genreAuthorityUri;
    private final String genreValueUriPrefix;

    public XmlTemplateRenderer() {
        this(DEFAULT_TEMPLATE_OBJECT_ID, DEFAULT_GENRE_AUTHORITY_URI, DEFAULT_GENRE_VALUE_URI_PREFIX);
    }

    public XmlTemplateRenderer(
            @Value("${mods.template.object-id:}") String templateObjectId,
            @Value("${mods.template.genre-authority-uri:}") String genreAuthorityUri,
            @Value("${mods.template.genre-value-uri-prefix:}") String genreValueUriPrefix) {
        this.templateObjectId = defaultIfBlank(templateObjectId, DEFAULT_TEMPLATE_OBJECT_ID);
        this.genreAuthorityUri = defaultIfBlank(genreAuthorityUri, DEFAULT_GENRE_AUTHORITY_URI);
        this.genreValueUriPrefix = defaultIfBlank(genreValueUriPrefix, DEFAULT_GENRE_VALUE_URI_PREFIX);
    }

    public String buildXml(Map<String, String> rec) {
        try {
            String result = getTemplate();
            result = applyConfiguredPlaceholders(result);
            result = applyPlaceholders(result, rec);
            result = applyLegacyFallbacks(result, rec);
            return removeEmptySubtitle(result, rec);
        } catch (Exception e) {
            log.error("Error generating XML for record: {}", rec, e);
            throw new ImportFailedException("Error generating XML for record: " + rec, e);
        }
    }

    private String getTemplate() throws Exception {
        if (templateCache == null) {
            synchronized (this) {
                if (templateCache == null) {
                    URI templateUri = getClass().getResource("/mods_template.xml").toURI();
                    templateCache = Files.readString(Paths.get(templateUri), StandardCharsets.UTF_8);
                }
            }
        }
        return templateCache;
    }

    private String applyConfiguredPlaceholders(String template) {
        return template.replace("${template.object.id}", escapeXml(templateObjectId))
                       .replace("${template.genre.authorityUri}", escapeXml(genreAuthorityUri))
                       .replace("${template.genre.valueUri}", escapeXml(genreValueUriPrefix) + "${mods.genre}");
    }

    private String applyPlaceholders(String template, Map<String, String> rec) {
        String result = template;
        for (Map.Entry<String, String> e : rec.entrySet()) {
            String placeholder = "${" + e.getKey() + "}";
            String value = escapeXml(e.getValue());
            result = result.replace(placeholder, value);
        }
        return result;
    }

    private String applyLegacyFallbacks(String template, Map<String, String> rec) {
        return template.replace("${title_main}", escapeXml(rec.get("mods.title")))
                       .replace("${title_subtitle}", escapeXml(rec.get("mods.title.subtitle")))
                       .replace("${aut}", escapeXml(rec.get("mods.author")))
                       .replace("${genre}", escapeXml(rec.get("mods.genre")))
                       .replace("${abstract}", escapeXml(rec.get("mods.abstract")))
                       .replace("${dateIssued}", escapeXml(rec.get("mods.dateIssued")))
                       .replace("${yearIssued}", escapeXml(rec.get("mods.yearIssued")))
                       .replace("${classification}", escapeXml(rec.get("mods.classification")));
    }

    private String removeEmptySubtitle(String template, Map<String, String> rec) {
        String subtitle = rec.getOrDefault("mods.title.subtitle", "").trim();
        if (subtitle.isEmpty()) {
            return template.replaceAll("(?s)\\s*<mods:subTitle>\\s*</mods:subTitle>", "");
        }
        return template;
    }

    private String escapeXml(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return value.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;")
                    .replace("'", "&apos;");
    }

    private String defaultIfBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
