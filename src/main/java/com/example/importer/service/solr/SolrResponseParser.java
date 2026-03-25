package com.example.importer.service.solr;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class SolrResponseParser {

    private final ObjectMapper objectMapper;

    public SolrResponseParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public JsonNode parseResponse(String body) throws IOException {
        return objectMapper.readTree(body);
    }

    public int getNumFound(JsonNode root) {
        return root.path("response").path("numFound").asInt();
    }

    public List<String> getDuplicateIds(JsonNode root) {
        List<String> duplicateIds = new ArrayList<>();
        JsonNode docs = root.path("response").path("docs");
        for (JsonNode doc : docs) {
            String id = doc.path("id").asText();
            if (!id.isEmpty()) {
                duplicateIds.add(id);
            }
        }
        return duplicateIds;
    }
}
