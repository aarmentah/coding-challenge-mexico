package com.synapsesai.arbitrage.engine.properties;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;

import lombok.Getter;
import lombok.Setter;

/**
 * Externalized configuration for arbitrage detection and publishing.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "arbitrage")
public class ArbitrageProperties {

    @NestedConfigurationProperty
    private final Topic topic = new Topic();

    private Map<String, BigDecimal> fee = new LinkedHashMap<>();

    private BigDecimal defaultFee = new BigDecimal("0.001");

    private BigDecimal defaultVolume = new BigDecimal("0.01");

    private BigDecimal minimumNetProfit = BigDecimal.ZERO;

    private String baseSymbol = "BTC";

    private long deduplicationWindowMs = 1_000L;

    /**
     * Returns the configured fee rate for the given exchange, or the default fee if not configured.
     */
    public BigDecimal resolveFee(String exchange) {
        return fee.getOrDefault(exchange, defaultFee);
    }

    /**
     * Returns the set of exchanges with explicitly configured fee rates.
     */
    public Set<String> getSupportedExchanges() {
        return Set.copyOf(fee.keySet());
    }

    @Getter
    @Setter
    public static class Topic {

        private String opportunity = "arbitrage.opportunity";
    }
}
