package com.example.importer.util;

import org.springframework.web.client.HttpStatusCodeException;

public final class HttpErrorFormatter {
    public String format(HttpStatusCodeException ex, String label) {
        return String.format(
            "%s %d: %s",
            label,
            ex.getStatusCode().value(),
            ex.getResponseBodyAsString()
        );
    }
}
