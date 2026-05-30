package com.synapsesai.arbitrage.engine.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.springframework.stereotype.Service;

import com.synapsesai.arbitrage.engine.model.ArbitrageOpportunity;

/**
 * In-memory ring buffer for the most recently detected arbitrage opportunities.
 */
@Service
public class ArbitrageOpportunityCache {

    private static final int DEFAULT_CAPACITY = 100;

    private final int capacity;
    private final List<ArbitrageOpportunity> opportunities = Collections.synchronizedList(new ArrayList<>());

    public ArbitrageOpportunityCache() {
        this(DEFAULT_CAPACITY);
    }

    ArbitrageOpportunityCache(int capacity) {
        this.capacity = capacity;
    }

    /**
     * Adds a new opportunity at the front and trims the cache to the configured capacity.
     */
    public void add(ArbitrageOpportunity opportunity) {
        synchronized (opportunities) {
            opportunities.add(0, opportunity);
            while (opportunities.size() > capacity) {
                opportunities.remove(opportunities.size() - 1);
            }
        }
    }

    /**
     * Returns a snapshot of all cached opportunities, newest first.
     */
    public List<ArbitrageOpportunity> getAll() {
        synchronized (opportunities) {
            return List.copyOf(opportunities);
        }
    }

    /**
     * Clears all cached opportunities.
     */
    public void clear() {
        opportunities.clear();
    }

    /**
     * Returns the number of cached opportunities.
     */
    public int size() {
        return opportunities.size();
    }
}
