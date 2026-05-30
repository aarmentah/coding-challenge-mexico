package com.synapsesai.execution.simulator.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;

import org.springframework.stereotype.Component;

import com.synapsesai.execution.simulator.model.SimulatedTrade;
import com.synapsesai.execution.simulator.model.SimulatedTradeStatus;
import com.synapsesai.execution.simulator.properties.SimulationProperties;

/**
 * In-memory ring buffer for the most recent simulated trades.
 */
@Component
public class TradeCache {

    private final ConcurrentLinkedDeque<SimulatedTrade> trades = new ConcurrentLinkedDeque<>();
    private final int maxTradesInMemory;

    public TradeCache(SimulationProperties simulationProperties) {
        this.maxTradesInMemory = simulationProperties.getMaxTradesInMemory();
    }

    /**
     * Stores a trade and trims the cache to the configured maximum size.
     */
    public void add(SimulatedTrade trade) {
        trades.addFirst(trade);
        while (trades.size() > maxTradesInMemory) {
            trades.removeLast();
        }
    }

    public List<SimulatedTrade> getAll() {
        return sortedCopy(trades);
    }

    public List<SimulatedTrade> getExecuted() {
        return sortedCopy(trades.stream()
                .filter(trade -> trade.status() == SimulatedTradeStatus.EXECUTED)
                .toList());
    }

    public List<SimulatedTrade> getRejected() {
        return sortedCopy(trades.stream()
                .filter(trade -> trade.status() == SimulatedTradeStatus.REJECTED)
                .toList());
    }

    /**
     * Returns the most recent trades sorted by execution time descending.
     */
    public List<SimulatedTrade> getLastTrades(int limit) {
        if (limit <= 0) {
            return List.of();
        }
        List<SimulatedTrade> sorted = sortedCopy(trades);
        if (sorted.size() <= limit) {
            return sorted;
        }
        return List.copyOf(sorted.subList(0, limit));
    }

    public void clear() {
        trades.clear();
    }

    private List<SimulatedTrade> sortedCopy(Iterable<SimulatedTrade> source) {
        List<SimulatedTrade> copy = new ArrayList<>();
        source.forEach(copy::add);
        copy.sort(Comparator.comparing(SimulatedTrade::executedAt).reversed());
        return List.copyOf(copy);
    }
}
