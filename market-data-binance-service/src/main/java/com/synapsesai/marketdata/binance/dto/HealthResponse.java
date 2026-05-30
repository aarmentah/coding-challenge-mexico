package com.synapsesai.marketdata.binance.dto;

import java.time.Instant;

/**
 * Simple health snapshot for downstream consumers and ops.
 */
public record HealthResponse(
        String service,
        String exchange,
        boolean connected,
        int cachedTickers,
        Instant lastUpdate,
        boolean redisConnected,
        Instant lastPublishedAt,
        long publishedMessages
) {
}
