package com.synapsesai.arbitrage.engine.service;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.synapsesai.arbitrage.engine.dto.MarketTicker;

/**
 * In-memory cache of the latest ticker per exchange.
 */
@Service
public class MarketTickerCache {

    private static final int MINIMUM_EXCHANGES = 2;

    private final Map<String, MarketTicker> cache = new ConcurrentHashMap<>();

    /**
     * Stores or replaces the latest ticker for the given exchange.
     */
    public void update(MarketTicker ticker) {
        cache.put(ticker.exchange(), ticker);
    }

    /**
     * Returns the latest ticker for the given exchange, if present.
     */
    public MarketTicker get(String exchange) {
        return cache.get(exchange);
    }

    /**
     * Returns all cached tickers keyed by exchange.
     */
    public Map<String, MarketTicker> getAll() {
        return Map.copyOf(cache);
    }

    /**
     * Returns the set of exchanges with at least one cached ticker.
     */
    public Set<String> getAvailableExchanges() {
        return Set.copyOf(cache.keySet());
    }

    /**
     * Returns true when at least two exchanges have cached tickers.
     */
    public boolean hasMinimumExchanges() {
        return cache.size() >= MINIMUM_EXCHANGES;
    }

    /**
     * Clears all cached tickers.
     */
    public void clear() {
        cache.clear();
    }

    /**
     * Returns the number of cached exchanges.
     */
    public int size() {
        return cache.size();
    }

    /**
     * Returns all cached tickers as a collection.
     */
    public Collection<MarketTicker> values() {
        return cache.values();
    }
}
