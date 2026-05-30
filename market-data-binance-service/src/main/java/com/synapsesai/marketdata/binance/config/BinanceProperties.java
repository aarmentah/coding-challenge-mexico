package com.synapsesai.marketdata.binance.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Getter;
import lombok.Setter;

/**
 * Externalized configuration for the Binance market data integration.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "binance")
public class BinanceProperties {

    private static final String DEFAULT_WEBSOCKET_URL =
            "wss://stream.binance.com:9443/ws/btcusdt@bookTicker";

    private String exchange = "BINANCE";
    private String symbol = "BTCUSDT";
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
