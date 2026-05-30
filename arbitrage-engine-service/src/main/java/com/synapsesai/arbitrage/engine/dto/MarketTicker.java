package com.synapsesai.arbitrage.engine.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Normalized best bid/ask snapshot published by market-data services.
 */
public record MarketTicker(
        String exchange,
        String symbol,
        BigDecimal bidPrice,
        BigDecimal bidQty,
        BigDecimal askPrice,
        BigDecimal askQty,
        BigDecimal spread,
        Instant eventTime,
        Instant receivedAt
) {
}
