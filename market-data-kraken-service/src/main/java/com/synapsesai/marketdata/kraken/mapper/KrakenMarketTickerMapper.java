package com.synapsesai.marketdata.kraken.mapper;

import java.math.BigDecimal;
import java.time.Instant;

import org.springframework.stereotype.Component;

import com.synapsesai.marketdata.kraken.config.KrakenProperties;
import com.synapsesai.marketdata.kraken.dto.KrakenTickerData;
import com.synapsesai.marketdata.kraken.model.MarketTicker;

import lombok.RequiredArgsConstructor;

/**
 * Maps raw Kraken ticker payloads into the normalized domain model.
 *
 * <p>Symbol normalization: Kraken uses {@code BTC/USD} on the wire, but downstream
 * arbitrage services compare venues with a slash-free key ({@code BTCUSD}, aligned with
 * Binance {@code BTCUSDT} style). The cache and REST paths therefore use
 * {@code kraken.normalized-symbol} ({@code BTCUSD}) rather than the raw Kraken pair.
 */
@Component
@RequiredArgsConstructor
public class KrakenMarketTickerMapper {

    private final KrakenProperties krakenProperties;

    /**
     * Converts a Kraken ticker data row into a normalized ticker with spread and timestamps.
     */
    public MarketTicker toMarketTicker(KrakenTickerData data) {
        BigDecimal bidPrice = data.getBid();
        BigDecimal askPrice = data.getAsk();
        BigDecimal spread = askPrice.subtract(bidPrice);
        Instant receivedAt = Instant.now();

        // Kraken ticker v2 payloads do not include event time; fallback to receive time
        Instant eventTime = receivedAt;

        return new MarketTicker(
                krakenProperties.getExchange(),
                krakenProperties.getNormalizedSymbol(),
                bidPrice,
                data.getBidQty(),
                askPrice,
                data.getAskQty(),
                spread,
                eventTime,
                receivedAt
        );
    }
}
