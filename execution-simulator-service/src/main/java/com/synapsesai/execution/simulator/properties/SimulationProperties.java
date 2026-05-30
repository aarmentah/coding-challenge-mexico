package com.synapsesai.execution.simulator.properties;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;

import lombok.Getter;
import lombok.Setter;

/**
 * Simulation settings including initial wallet balances, quote asset mapping, and demo defaults.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "simulation")
public class SimulationProperties {

    private static final BigDecimal DEFAULT_DEMO_FEE = new BigDecimal("0.001");

    private String baseSymbol = "BTC";

    private Map<String, String> quoteAssets = new LinkedHashMap<>();

    private int maxTradesInMemory = 200;

    private boolean approvalRequired = true;

    private Map<String, Map<String, BigDecimal>> wallets = new LinkedHashMap<>();

    @NestedConfigurationProperty
    private final Valuation valuation = new Valuation();

    @NestedConfigurationProperty
    private final Demo demo = new Demo();

    /**
     * Returns exchanges configured via wallets or quote-asset mappings.
     */
    public Set<String> getSupportedExchanges() {
        return Stream.concat(wallets.keySet().stream(), quoteAssets.keySet().stream())
                .map(exchange -> exchange.trim().toUpperCase())
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
    }

    /**
     * Returns the configured demo fee rate for an exchange, or a global default when missing.
     */
    public BigDecimal resolveDemoFee(String exchange) {
        if (exchange == null || exchange.isBlank()) {
            return DEFAULT_DEMO_FEE;
        }
        String normalizedExchange = exchange.trim().toUpperCase();
        return demo.getDefaultFee().getOrDefault(normalizedExchange, DEFAULT_DEMO_FEE);
    }

    @Getter
    @Setter
    public static class Valuation {

        private BigDecimal btcPriceUsd = new BigDecimal("74000");
    }

    @Getter
    @Setter
    public static class Demo {

        private Map<String, BigDecimal> defaultFee = new LinkedHashMap<>();
    }
}
