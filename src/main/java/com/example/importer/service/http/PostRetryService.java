package com.example.importer.service.http;

import java.nio.file.Path;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

import com.example.importer.exception.ImportFailedException;
import com.example.importer.service.logging.parser.ImportLogWriter;

/**
 * Sends POST requests with retry and error handling.
 */
@Service
public class PostRetryService {
    private static final Logger log = LoggerFactory.getLogger(PostRetryService.class);

    @Value("${mycore.api.url}")
    private String apiUrl;

    @Value("${mycore.import.max-retries:3}")
    private int maxRetries;

    @Value("${mycore.import.retry-delay-ms:2000}")
    private long retryDelayMs;

    private final RestTemplate rest;
    private final ImportLogWriter logWriter;

    public PostRetryService(RestTemplate rest, ImportLogWriter logWriter) {
        this.rest = rest;
        this.logWriter = logWriter;
    }

    public void postWithRetry(String xmlBody, HttpHeaders headers, Map<String, String> rec, Path logFile) {
        int attempt = 0;
        String recContext = logWriter.buildRecordContext(rec);
        while (attempt < maxRetries) {
            try {
                ResponseEntity<String> resp = sendPost(xmlBody, headers);
                logWriter.writeSuccess(logFile, rec, resp);
                return;

            } catch (HttpStatusCodeException ex) {
                if (ex.getStatusCode().is4xxClientError()) {
                    handleClientError(ex, recContext);
                }
                attempt = handleServerError(ex, recContext, rec, logFile, attempt);
            } catch (Exception e) {
                attempt = handleTransientError(e, rec, logFile, attempt);
            }
        }
    }

    private ResponseEntity<String> sendPost(String xmlBody, HttpHeaders headers) {
        return rest.exchange(
            apiUrl,
            HttpMethod.POST,
            buildRequest(xmlBody, headers),
            String.class
        );
    }

    private HttpEntity<String> buildRequest(String body, HttpHeaders headers) {
        return new HttpEntity<>(body, headers);
    }

    private void handleClientError(HttpStatusCodeException ex, String recContext) {
        String errMsg = String.format(
            "CLIENT ERROR %d: %s%s",
            ex.getStatusCode().value(),
            ex.getResponseBodyAsString(),
            recContext
        );
        log.error(errMsg, ex);
        throw new ImportFailedException(errMsg, ex);
    }

    private int handleServerError(
            HttpStatusCodeException ex,
            String recContext,
            Map<String, String> rec,
            Path logFile,
            int attempt) {
        log.warn(
            "SERVER ERROR {}: {}{}",
            ex.getStatusCode().value(),
            ex.getResponseBodyAsString(),
            recContext
        );
        int nextAttempt = attempt + 1;
        if (nextAttempt >= maxRetries) {
            logWriter.writeError(
                logFile,
                "SERVER ERROR " + ex.getStatusCode().value() + ": " + ex.getResponseBodyAsString(),
                rec
            );
        } else {
            safeSleep();
        }
        return nextAttempt;
    }

    private int handleTransientError(Exception e, Map<String, String> rec, Path logFile, int attempt) {
        int nextAttempt = attempt + 1;
        if (nextAttempt >= maxRetries) {
            logWriter.writeError(logFile, "ERROR after retries: " + e.getMessage(), rec);
        } else {
            safeSleep();
        }
        return nextAttempt;
    }

    private void safeSleep() {
        try {
            Thread.sleep(retryDelayMs);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            log.error("Import interrupted during retry delay", ie);
            throw new ImportFailedException("Import interrupted during retry delay", ie);
        }
    }
}
