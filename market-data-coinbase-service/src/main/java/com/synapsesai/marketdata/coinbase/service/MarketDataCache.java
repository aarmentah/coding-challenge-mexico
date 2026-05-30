package com.synapsesai.marketdata.coinbase.service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.synapsesai.marketdata.coinbase.model.MarketTicker;

/**
 * In-memory store for the latest normalized market tickers keyed by exchange and symbol.
 */
@Service
public class MarketDataCache {

    private static final String KEY_SEPARATOR = ":";

    private final ConcurrentHashMap<String, MarketTicker> cache = new ConcurrentHashMap<>();
    private volatile java.time.Instant lastUpdateAt;

    /**
     * Stores or replaces the latest ticker for the given exchange and symbol.
     */
    public void update(MarketTicker ticker) {
        cache.put(buildKey(ticker.exchange(), ticker.symbol()), ticker);
        lastUpdateAt = ticker.receivedAt();
    }

    /**
     * Returns all tickers currently held in memory.
     */
    public Collection<MarketTicker> getAll() {
        return List.copyOf(cache.values());
    }

    /**
     * Returns the latest ticker for the given exchange and symbol, if present.
     */
    public Optional<MarketTicker> get(String exchange, String symbol) {
        return Optional.ofNullable(cache.get(buildKey(exchange, symbol)));
    }

    /**
     * Returns the timestamp of the most recent cache update.
     */
    public Optional<java.time.Instant> getLastUpdateAt() {
        return Optional.ofNullable(lastUpdateAt);
    }

    /**
     * Returns the number of tickers currently cached.
     */
    public int size() {
        return cache.size();
    }

    /**
     * Clears all cached tickers.
     */
    public void clear() {
        cache.clear();
        lastUpdateAt = null;
    }

    private String buildKey(String exchange, String symbol) {
        return exchange.toUpperCase() + KEY_SEPARATOR + symbol.toUpperCase();
    }
}
