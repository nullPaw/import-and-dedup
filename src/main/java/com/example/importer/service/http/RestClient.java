package com.example.importer.service.http;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.ParserConfigurationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import org.xml.sax.SAXException;

import com.example.importer.exception.ImportFailedException;
import com.example.importer.model.RecordContext;
import com.example.importer.service.logging.parser.ImportLogWriter;
import com.example.importer.service.logging.DeletionLogWriter;
import com.example.importer.service.xml.OutgoingXmlDumper;
import com.example.importer.service.xml.XmlTemplateRenderer;
import com.example.importer.service.xml.XmlValidator;
import com.example.importer.util.HttpErrorFormatter;
import com.example.importer.util.RetryExecutor;

/**
 * Component responsible for posting MyCoRe object XML to MyCoRe repository
 * and logging the created item IDs.
 *
 * Converts metadata records into XML using a template,
 * sends HTTP POST requests with Basic Authentication,
 * and logs success or error outcomes to a temporary log file.
 */
@Component
public class RestClient {
    // DRY RUN mode: deve essere coerente con ImportService
    private static final Logger log = LoggerFactory.getLogger(RestClient.class);

    // MyCoRe API configuration from application.properties
    @Value("${mycore.api.url}")
    private String apiUrl;

    @Value("${mycore.import.dry-run:false}")
    private boolean dryRun;

    @Value("${mycore.import.max-retries:3}")
    private int maxRetries;

    @Value("${mycore.import.retry-delay-ms:2000}")
    private long retryDelayMs;

    private final RestTemplate rest;

    private final XmlTemplateRenderer xmlTemplateRenderer;
    private final XmlValidator xmlValidator;
    private final OutgoingXmlDumper outgoingXmlDumper;
    private final HttpErrorFormatter httpErrorFormatter;

    public RestClient(RestTemplate rest, XmlTemplateRenderer xmlTemplateRenderer, XmlValidator xmlValidator) {
        this.rest = rest;
        this.xmlTemplateRenderer = xmlTemplateRenderer;
        this.xmlValidator = xmlValidator;
        this.outgoingXmlDumper = new OutgoingXmlDumper();
        this.httpErrorFormatter = new HttpErrorFormatter();
    }

    /**
     * Verifica le credenziali MyCoRe effettuando una chiamata autenticata senza importare dati.
     * Lancia ImportFailedException su errore di autenticazione.
     * @param username HTTP Basic Auth username
     * @param password HTTP Basic Auth password
     * @return true se autenticazione riuscita
     * @throws ImportFailedException se autenticazione fallita
     */
    public boolean verifyLogin(String username, String password) {
        if (dryRun) {
            log.info("DRY RUN: would verify credentials for user '{}'.", username);
            return true;
        }
        try {
            // Effettua una chiamata GET all'endpoint protetto (può essere anche HEAD o POST vuota se preferisci)
            ResponseEntity<String> resp = rest.exchange(
                apiUrl,
                HttpMethod.GET,
                buildRequest(null, buildHeaders(username, password)),
                String.class
            );
            // Se la risposta è 2xx, autenticazione ok
            return resp.getStatusCode().is2xxSuccessful();
        } catch (HttpStatusCodeException ex) {
            if (ex.getStatusCode().is4xxClientError()) {
                String errMsg = httpErrorFormatter.format(ex, "CLIENT ERROR");
                log.error(errMsg, ex);
                throw new ImportFailedException(errMsg, ex);
            }
            log.error("Errore durante la verifica delle credenziali: {}", ex.getMessage(), ex);
            throw new ImportFailedException("Errore durante la verifica delle credenziali: " + ex.getMessage(), ex);
        } catch (RuntimeException e) {
            log.error("Errore durante la verifica delle credenziali: {}", e.getMessage(), e);
            throw new ImportFailedException("Errore durante la verifica delle credenziali: " + e.getMessage(), e);
        }
    }
    /**
     * Imports a list of metadata records into MyCoRe using HTTP Basic Auth.
     *
     * @param records  List of metadata maps for each record
     * @param username HTTP Basic Auth username
     * @param password HTTP Basic Auth password
     * @return Path to the import log file containing the created IDs and any errors
     * @throws ImportFailedException if any 4xx client error occurs,
     *                               or if log file creation/writing fails
     */
    public Path importRecords(List<Map<String, String>> records, String username, String password) {
        ImportLogWriter logWriter = new ImportLogWriter();
        RetryExecutor retryExecutor = new RetryExecutor(maxRetries, retryDelayMs);
        Path logFile = logWriter.createLogFile();

        for (Map<String, String> rec : records) {
            RecordContext recordContext = RecordContext.from(rec);
            String xmlBody = xmlTemplateRenderer.buildXml(rec);
            Path xmlDump = outgoingXmlDumper.dump(xmlBody);
            if (!isXmlWellFormed(xmlBody, xmlDump, logWriter, logFile, recordContext)) {
                continue;
            }

            if (dryRun) {
                logWriter.writeDryRun(logFile, rec, xmlDump);
                continue;
            }

            HttpHeaders headers = buildHeaders(username, password);
            postWithRetry(xmlBody, headers, recordContext, logWriter, logFile, retryExecutor);
        }

        return logFile;
    }

    /**
     * Deletes MyCoRe objects by ID using HTTP Basic Auth.
     *
     * @param ids list of object IDs to delete
     * @param username HTTP Basic Auth username
     * @param password HTTP Basic Auth password
     * @return Path to the deletion log file containing successes and errors
     */
    public Path deleteRecordsByIds(List<String> ids, String username, String password) {
        DeletionLogWriter logWriter = new DeletionLogWriter();
        RetryExecutor retryExecutor = new RetryExecutor(maxRetries, retryDelayMs);
        Path logFile = logWriter.createLogFile();
        HttpHeaders headers = buildHeaders(username, password);

        for (String rawId : ids) {
            String id = (rawId == null ? "" : rawId.trim());
            if (id.isBlank()) {
                logWriter.writeError(logFile, rawId, "ERROR: empty id");
                continue;
            }

            if (dryRun) {
                logWriter.writeDryRun(logFile, id);
                continue;
            }

            deleteWithRetry(id, headers, logWriter, logFile, retryExecutor);
        }

        return logFile;
    }

    private boolean isXmlWellFormed(
            String xmlBody,
            Path xmlDump,
            ImportLogWriter logWriter,
            Path logFile,
            RecordContext recordContext) {
        try {
            xmlValidator.validateWellFormed(xmlBody);
            return true;
        } catch (SAXException | IOException | ParserConfigurationException pex) {
            String msg = "XML not well-formed: " + pex.getMessage();
            log.warn("{}{}", msg, (xmlDump != null ? " -- saved to: " + xmlDump.toString() : ""));
            logWriter.writeError(logFile, recordContext,
                msg + (xmlDump != null ? " XML saved to: " + xmlDump.toString() : ""));
            return false;
        }
    }

    private HttpHeaders buildHeaders(String username, String password) {
        HttpHeaders headers = new HttpHeaders();
        // Ensure the Content-Type charset is explicitly UTF-8 so the HTTP client sends correct bytes
        headers.setContentType(new MediaType("application", "xml", StandardCharsets.UTF_8));
        headers.setAcceptCharset(List.of(StandardCharsets.UTF_8));
        headers.setBasicAuth(username, password);
        return headers;
    }

    private HttpHeaders buildPlainTextHeaders(String username, String password) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.TEXT_PLAIN);
        headers.setBasicAuth(username, password);
        return headers;
    }

    private HttpEntity<String> buildRequest(String body, HttpHeaders headers) {
        return new HttpEntity<>(body, headers);
    }

    private URI buildObjectUri(String id) {
        return UriComponentsBuilder.fromHttpUrl(apiUrl)
            .pathSegment(id)
            .build()
            .encode()
            .toUri();
    }

    private void postWithRetry(
            String xmlBody,
            HttpHeaders headers,
            RecordContext recordContext,
            ImportLogWriter logWriter,
            Path logFile,
            RetryExecutor retryExecutor) {
        String recContext = recordContext.toLogContext();
        retryExecutor
            .execute(() -> sendPost(xmlBody, headers), (ex, attempt, max) -> {
                if (ex instanceof HttpStatusCodeException httpEx) {
                    if (httpEx.getStatusCode().is4xxClientError()) {
                        String errMsg = httpErrorFormatter.format(httpEx, "CLIENT ERROR");
                        log.error(errMsg + recContext, httpEx);
                        throw new ImportFailedException(errMsg + recContext, httpEx);
                    }
                    String errMsg = httpErrorFormatter.format(httpEx, "SERVER ERROR");
                    log.warn(errMsg + recContext);
                    if (attempt >= max) {
                        logWriter.writeError(logFile, recordContext, errMsg);
                        return false;
                    }
                    return true;
                }
                if (attempt >= max) {
                    String errorMessage;
                    if (ex == null || ex.getMessage() == null) {
                        errorMessage = "unknown error";
                    } else {
                        errorMessage = ex.getMessage();
                    }
                    logWriter.writeError(logFile, recordContext, "ERROR after retries: " + errorMessage);
                    return false;
                }
                return true;
            })
            .ifPresent(resp -> logWriter.writeSuccess(
                logFile,
                recordContext,
                extractIdFromLocation(resp.getHeaders().getLocation())
            ));
    }

    /**
     * Extracts the created object ID from the Location header URI.
     *
     * @param location URI from the Location header
     * @return the ID string (or "UNKNOWN_ID" if missing)
     */
    private String extractIdFromLocation(URI location) {
        if (location == null) {
            return "UNKNOWN_ID";
        }
        String path = location.getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }

    private ResponseEntity<String> sendPost(String xmlBody, HttpHeaders headers) {
        return rest.exchange(
            apiUrl,
            HttpMethod.POST,
            buildRequest(xmlBody, headers),
            String.class
        );
    }

    private ResponseEntity<String> sendDelete(String id, HttpHeaders headers) {
        return rest.exchange(
            buildObjectUri(id),
            HttpMethod.DELETE,
            buildRequest(null, headers),
            String.class
        );
    }

    private void deleteWithRetry(
            String id,
            HttpHeaders headers,
            DeletionLogWriter logWriter,
            Path logFile,
            RetryExecutor retryExecutor) {
        retryExecutor
            .execute(() -> sendDelete(id, headers), (ex, attempt, max) -> {
                if (ex instanceof HttpStatusCodeException httpEx) {
                    if (httpEx.getStatusCode().is4xxClientError()) {
                        String errMsg = httpErrorFormatter.format(httpEx, "CLIENT ERROR");
                        if (httpEx.getStatusCode().value() == 401 || httpEx.getStatusCode().value() == 403) {
                            throw new ImportFailedException(errMsg, httpEx);
                        }
                        logWriter.writeError(logFile, id, errMsg);
                        return false;
                    }
                    String errMsg = httpErrorFormatter.format(httpEx, "SERVER ERROR");
                    if (attempt >= max) {
                        logWriter.writeError(logFile, id, errMsg);
                        return false;
                    }
                    return true;
                }
                if (attempt >= max) {
                    String errorMessage = (ex == null || ex.getMessage() == null) ? "unknown error" : ex.getMessage();
                    logWriter.writeError(logFile, id, "ERROR after retries: " + errorMessage);
                    return false;
                }
                return true;
            })
            .ifPresent(resp -> logWriter.writeSuccess(logFile, id, resp.getStatusCode().value()));
    }

    /**
     * Sets status of MyCoRe objects to "deleted" (soft delete) using HTTP Basic Auth.
     *
     * @param ids list of object IDs to mark as deleted
     * @param username HTTP Basic Auth username
     * @param password HTTP Basic Auth password
     * @return Path to the deletion log file containing successes and errors
     */
    public Path setRecordsStateToDeleted(List<String> ids, String username, String password) {
        DeletionLogWriter logWriter = new DeletionLogWriter();
        RetryExecutor retryExecutor = new RetryExecutor(maxRetries, retryDelayMs);
        Path logFile = logWriter.createLogFile();
        HttpHeaders headers = buildPlainTextHeaders(username, password);

        for (String rawId : ids) {
            String id = (rawId == null ? "" : rawId.trim());
            if (id.isBlank()) {
                logWriter.writeError(logFile, rawId, "ERROR: empty id");
                continue;
            }

            if (dryRun) {
                logWriter.writeDryRun(logFile, id);
                continue;
            }

            setStateWithRetry(id, headers, logWriter, logFile, retryExecutor);
        }

        return logFile;
    }

    private ResponseEntity<String> sendPutState(String id, String state, HttpHeaders headers) {
        URI uri = UriComponentsBuilder.fromHttpUrl(apiUrl)
            .pathSegment(id)
            .pathSegment("service")
            .pathSegment("state")
            .build()
            .encode()
            .toUri();
        return rest.exchange(
            uri,
            HttpMethod.PUT,
            buildRequest(state, headers),
            String.class
        );
    }

    private void setStateWithRetry(
            String id,
            HttpHeaders headers,
            DeletionLogWriter logWriter,
            Path logFile,
            RetryExecutor retryExecutor) {
        retryExecutor
            .execute(() -> sendPutState(id, "deleted", headers), (ex, attempt, max) -> {
                if (ex instanceof HttpStatusCodeException httpEx) {
                    if (httpEx.getStatusCode().is4xxClientError()) {
                        String errMsg = httpErrorFormatter.format(httpEx, "CLIENT ERROR");
                        if (httpEx.getStatusCode().value() == 401 || httpEx.getStatusCode().value() == 403) {
                            throw new ImportFailedException(errMsg, httpEx);
                        }
                        logWriter.writeError(logFile, id, errMsg);
                        return false;
                    }
                    String errMsg = httpErrorFormatter.format(httpEx, "SERVER ERROR");
                    if (attempt >= max) {
                        logWriter.writeError(logFile, id, errMsg);
                        return false;
                    }
                    return true;
                }
                if (attempt >= max) {
                    String errorMessage = (ex == null || ex.getMessage() == null) ? "unknown error" : ex.getMessage();
                    logWriter.writeError(logFile, id, "ERROR after retries: " + errorMessage);
                    return false;
                }
                return true;
            })
            .ifPresent(resp -> logWriter.writeSuccess(logFile, id, resp.getStatusCode().value()));
    }

}
