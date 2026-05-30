package com.synapsesai.marketdata.coinbase.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Getter;
import lombok.Setter;

/**
 * Externalized configuration for the Coinbase Advanced Trade market data integration.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "coinbase")
public class CoinbaseProperties {

    private static final String DEFAULT_WEBSOCKET_URL = "wss://advanced-trade-ws.coinbase.com";

    private String exchange = "COINBASE";
    private String productId = "BTC-USD";
    private String normalizedSymbol = "BTCUSD";
    private String channel = "ticker";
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
