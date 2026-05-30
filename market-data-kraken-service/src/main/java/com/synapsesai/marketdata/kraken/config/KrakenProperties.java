package com.synapsesai.marketdata.kraken.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Getter;
import lombok.Setter;

/**
 * Externalized configuration for the Kraken market data integration.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "kraken")
public class KrakenProperties {

    private static final String DEFAULT_WEBSOCKET_URL = "wss://ws.kraken.com/v2";

    private String exchange = "KRAKEN";
    private String symbol = "BTC/USD";
    private String normalizedSymbol = "BTCUSD";
    private WebSocket websocket = new WebSocket();
    private Reconnect reconnect = new Reconnect();

    @Getter
    @Setter
    public static class WebSocket {

        private String url = DEFAULT_WEBSOCKET_URL;
        private boolean autoStart = true;
    }

    @Getter
    @Setter
    public static class Reconnect {

        private long initialDelayMs = 1_000;
        private long maxDelayMs = 30_000;
    }
}
