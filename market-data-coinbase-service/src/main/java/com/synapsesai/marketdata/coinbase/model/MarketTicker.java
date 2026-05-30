package com.synapsesai.marketdata.coinbase.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Normalized best bid/ask snapshot for a trading pair on an exchange.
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
