package com.synapsesai.arbitrage.engine.dto;

import java.time.Instant;
import java.util.Set;

/**
 * Lightweight health snapshot for ops and downstream consumers.
 */
public record HealthResponse(
        String service,
        String subscribedTopic,
        String publishTopic,
        Set<String> cachedExchanges,
        int cachedExchangeCount,
        int detectedOpportunities,
        Instant lastTickerReceivedAt,
        Instant lastOpportunityDetectedAt,
        Set<String> supportedExchanges
) {
}
