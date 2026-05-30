package com.synapsesai.arbitrage.engine.service;

import java.math.BigDecimal;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.synapsesai.arbitrage.engine.properties.ArbitrageProperties;

/**
 * Prevents publishing the same arbitrage opportunity too frequently within a configurable time window.
 */
@Service
public class OpportunityDeduplicationService {

    private final ConcurrentHashMap<String, Long> recentKeys = new ConcurrentHashMap<>();
    private final ArbitrageProperties arbitrageProperties;

    public OpportunityDeduplicationService(ArbitrageProperties arbitrageProperties) {
        this.arbitrageProperties = arbitrageProperties;
    }

    /**
     * Returns true when the opportunity should be published (not a duplicate within the deduplication window).
     */
    public boolean shouldPublish(String buyExchange, String sellExchange,
                                 BigDecimal buyPrice, BigDecimal sellPrice) {
        String key = buildKey(buyExchange, sellExchange, buyPrice, sellPrice);
        long now = System.currentTimeMillis();
        long windowMs = arbitrageProperties.getDeduplicationWindowMs();

        Long lastSeen = recentKeys.get(key);
        if (lastSeen != null && (now - lastSeen) < windowMs) {
            return false;
        }

        recentKeys.put(key, now);
        evictExpired(now, windowMs);
        return true;
    }

    private String buildKey(String buyExchange, String sellExchange,
                            BigDecimal buyPrice, BigDecimal sellPrice) {
        return buyExchange + ":" + sellExchange + ":" + buyPrice.toPlainString() + ":" + sellPrice.toPlainString();
    }

    private void evictExpired(long now, long windowMs) {
        Iterator<Map.Entry<String, Long>> iterator = recentKeys.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Long> entry = iterator.next();
            if ((now - entry.getValue()) >= windowMs) {
                iterator.remove();
            }
        }
    }
}
