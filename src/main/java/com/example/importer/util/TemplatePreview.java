package com.example.importer.util;

import java.io.PrintWriter;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

public class TemplatePreview {
    public static void main(String[] args) throws Exception {
        URI templateUri = TemplatePreview.class.getResource("/mods_template.xml").toURI();
        String template = Files.readString(Paths.get(templateUri), StandardCharsets.UTF_8);
        Map<String,String> rec = new HashMap<>();
        rec.put("mods.genre", "bachelor_thesis");
        rec.put("mods.type", "bachelor_thesis");
        rec.put("mods.title", "Berufswahlmotive von Lehrpersonen und Lehramtsstudierenden in Frankreich");
        rec.put("title_subtitle", "Untertitel esempio");
        rec.put("mods.author.displayForm", "Erni, Selina");
        rec.put("mods.author.family", "Erni");
        rec.put("mods.author.given", "Selina");
        rec.put("dateIssued", "2024");

        String result = template;
        for (Map.Entry<String,String> e : rec.entrySet()) {
            result = result.replace("${" + e.getKey() + "}", e.getValue());
        }
        // Also replace legacy placeholders
        result = result.replace("${title_subtitle}", rec.getOrDefault("title_subtitle", ""));
        result = result.replace("${dateIssued}", rec.getOrDefault("dateIssued", ""));

        PrintWriter out = new PrintWriter(System.out, true);
        out.println(result);
    }
}
