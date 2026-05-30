package com.synapsesai.marketdata.coinbase.mapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeParseException;

import org.springframework.stereotype.Component;

import com.synapsesai.marketdata.coinbase.dto.CoinbaseTickerData;
import com.synapsesai.marketdata.coinbase.model.MarketTicker;
import com.synapsesai.marketdata.coinbase.properties.CoinbaseProperties;
import com.synapsesai.marketdata.coinbase.service.CoinbaseLevel2Book;

import lombok.RequiredArgsConstructor;

/**
 * Maps raw Coinbase ticker payloads into the normalized domain model.
 *
 * <p>Symbol normalization: Coinbase uses {@code BTC-USD} on the wire, but downstream
 * arbitrage services compare venues with a slash-free key ({@code BTCUSD}).
 *
 * <p>When Coinbase does not include size fields (e.g. {@code ticker_batch}), bid/ask
 * quantities default to {@link BigDecimal#ZERO}.
 */
@Component
@RequiredArgsConstructor
public class CoinbaseMarketTickerMapper {

    private final CoinbaseProperties coinbaseProperties;

    /**
     * Converts a Coinbase ticker entry into a normalized ticker with spread and timestamps.
     */
    public MarketTicker toMarketTicker(CoinbaseTickerData data, String messageTimestamp) {
        BigDecimal bidPrice = data.getBestBid();
        BigDecimal askPrice = data.getBestAsk();
        BigDecimal bidQty = defaultQuantity(data.getBestBidQuantity());
        BigDecimal askQty = defaultQuantity(data.getBestAskQuantity());
        BigDecimal spread = askPrice.subtract(bidPrice);
        Instant receivedAt = Instant.now();
        Instant eventTime = parseEventTime(messageTimestamp, receivedAt);

        return new MarketTicker(
                coinbaseProperties.getExchange(),
                coinbaseProperties.getNormalizedSymbol(),
                bidPrice,
                bidQty,
                askPrice,
                askQty,
                spread,
                eventTime,
                receivedAt
        );
    }

    /**
     * Builds a normalized ticker from the in-memory level2 best bid/ask snapshot.
     */
    public MarketTicker fromLevel2Book(CoinbaseLevel2Book.BestBidAsk bestBidAsk, String messageTimestamp) {
        BigDecimal spread = bestBidAsk.askPrice().subtract(bestBidAsk.bidPrice());
        Instant receivedAt = Instant.now();
        Instant eventTime = parseEventTime(messageTimestamp, receivedAt);

        return new MarketTicker(
                coinbaseProperties.getExchange(),
                coinbaseProperties.getNormalizedSymbol(),
                bestBidAsk.bidPrice(),
                defaultQuantity(bestBidAsk.bidQty()),
                bestBidAsk.askPrice(),
                defaultQuantity(bestBidAsk.askQty()),
                spread,
                eventTime,
                receivedAt
        );
    }

    private BigDecimal defaultQuantity(BigDecimal quantity) {
        return quantity != null ? quantity : BigDecimal.ZERO;
    }

    private Instant parseEventTime(String messageTimestamp, Instant fallback) {
        if (messageTimestamp == null || messageTimestamp.isBlank()) {
            return fallback;
        }
        try {
            return Instant.parse(messageTimestamp);
        } catch (DateTimeParseException exception) {
            return fallback;
        }
    }
}
