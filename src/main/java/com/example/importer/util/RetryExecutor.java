package com.example.importer.util;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.importer.exception.ImportFailedException;

public final class RetryExecutor {
    private static final Logger log = LoggerFactory.getLogger(RetryExecutor.class);

    private final int maxRetries;
    private final long retryDelayMs;

    public RetryExecutor(int maxRetries, long retryDelayMs) {
        this.maxRetries = maxRetries;
        this.retryDelayMs = retryDelayMs;
    }

    public <T> Optional<T> execute(Retryable<T> action, RetryErrorHandler errorHandler) {
        int attempt = 0;
        while (attempt < maxRetries) {
            try {
                return Optional.ofNullable(action.execute());
            } catch (Exception ex) {
                attempt++;
                boolean retry = errorHandler.shouldRetry(ex, attempt, maxRetries);
                if (!retry || attempt >= maxRetries) {
                    return Optional.empty();
                }
                safeSleep();
            }
        }
        return Optional.empty();
    }

    @FunctionalInterface
    public interface Retryable<T> {
        T execute() throws Exception;
    }

    @FunctionalInterface
    public interface RetryErrorHandler {
        boolean shouldRetry(Exception ex, int attempt, int maxRetries);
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
