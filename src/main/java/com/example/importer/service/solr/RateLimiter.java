package com.example.importer.service.solr;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class RateLimiter {

    private static final Logger logger = LoggerFactory.getLogger(RateLimiter.class);

    @Value("${solr.rate.limit.delay.ms:500}")
    private long solrQueryDelayMs;

    private long lastQueryTimeMs = 0;

    /**
     * Apply rate limiting delay to avoid 403 FORBIDDEN from Solr server.
     * Ensures minimum delay between consecutive queries.
     */
    public void await() {
        long timeSinceLastQuery = System.currentTimeMillis() - lastQueryTimeMs;
        if (timeSinceLastQuery < solrQueryDelayMs) {
            long delayNeeded = solrQueryDelayMs - timeSinceLastQuery;
            logger.debug("Rate limiting: waiting {} ms before Solr query", delayNeeded);
            try {
                Thread.sleep(delayNeeded);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        lastQueryTimeMs = System.currentTimeMillis();
    }
}
