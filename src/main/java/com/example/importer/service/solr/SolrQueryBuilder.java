package com.example.importer.service.solr;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class SolrQueryBuilder {

    public String buildExactQuery(String title, List<String> authors, String yearIssued, String type) {
        String authorQuery = "";
        if (authors != null && !authors.isEmpty()) {
            List<String> authorQueries = new ArrayList<>();
            for (String auth : authors) {
                authorQueries.add(String.format("mods.author:\"%s\"", escapeSolr(auth)));
            }
            authorQuery = " AND " + String.join(" AND ", authorQueries);
        }

        if (type == null || type.isEmpty()) {
            return String.format(
                "mods.title:\"%s\"%s AND mods.yearIssued:\"%s\"",
                escapeSolr(title), authorQuery, escapeSolr(yearIssued)
            );
        }

        return String.format(
            "mods.title:\"%s\"%s AND mods.yearIssued:\"%s\" AND mods.type:\"%s\"",
            escapeSolr(title), authorQuery, escapeSolr(yearIssued), escapeSolr(type)
        );
    }

    public String buildFuzzyQuery(String title, List<String> authors, String yearIssued) {
        String fuzzyTitleQuery = Arrays.stream(title.split("\\s+"))
            .filter(word -> word.length() > 3)
            .filter(word -> word.chars().anyMatch(ch -> Character.isLetterOrDigit(ch)))
            .map(word -> String.format("mods.title:%s~", escapeSolr(word)))
            .collect(Collectors.joining(" AND "));

        if (fuzzyTitleQuery.isEmpty()) {
            return null;
        }

        String fuzzyAuthorQuery = "";
        if (authors != null && !authors.isEmpty()) {
            List<String> limitedAuthors = authors.subList(0, Math.min(authors.size(), 3));
            List<String> fuzzyAuthorQueries = new ArrayList<>();
            for (String auth : limitedAuthors) {
                if (auth.contains(",")) {
                    String[] parts = auth.split(",", 2);
                    if (parts.length == 2) {
                        String lastName = parts[0].trim();
                        if (!lastName.isEmpty()) {
                            fuzzyAuthorQueries.add(String.format("mods.author:%s*", escapeSolr(lastName)));
                        }
                    }
                } else {
                    fuzzyAuthorQueries.add(String.format("mods.author:%s*", escapeSolr(auth)));
                }
            }
            if (!fuzzyAuthorQueries.isEmpty()) {
                fuzzyAuthorQuery = " AND (" + String.join(" OR ", fuzzyAuthorQueries) + ")";
            }
        }

        return String.format("%s%s AND mods.yearIssued:\"%s\"",
                             fuzzyTitleQuery, fuzzyAuthorQuery, escapeSolr(yearIssued));
    }

    public URI buildQueryUri(String solrUrl, String query) {
        return UriComponentsBuilder.fromUriString(solrUrl)
            .queryParam("core", "main")
            .queryParam("q", query)
            .queryParam("wt", "json")
            .build()
            .encode()
            .toUri();
    }

    private String escapeSolr(String input) {
        if (input == null) {
            return "";
        }

        String processedInput = input
            .replaceAll("\\s+-", " ")
            .replaceAll("-\\s+", " ")
            .replaceAll("\\s+-\\s+", " ")
            .replace("-", " ")
            .replaceAll("\\s+", " ")
            .trim();

        return processedInput.replaceAll("([+!(){}\\[\\]^\"~*?:\\\\])", "\\\\$1");
    }
}
