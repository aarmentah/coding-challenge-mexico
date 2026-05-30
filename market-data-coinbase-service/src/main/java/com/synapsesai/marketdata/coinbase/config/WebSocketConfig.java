package com.synapsesai.marketdata.coinbase.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.socket.client.ReactorNettyWebSocketClient;

import com.synapsesai.marketdata.coinbase.properties.CoinbaseProperties;

import reactor.netty.http.client.HttpClient;
import reactor.netty.http.client.WebsocketClientSpec;

/**
 * WebSocket and Coinbase-related Spring configuration.
 */
@Configuration
@EnableConfigurationProperties(CoinbaseProperties.class)
public class WebSocketConfig {

    private static final int MAX_WEBSOCKET_FRAME_BYTES = 10 * 1024 * 1024;

    @Bean
    public ReactorNettyWebSocketClient reactorNettyWebSocketClient() {
        return new ReactorNettyWebSocketClient(
                HttpClient.create(),
                () -> WebsocketClientSpec.builder().maxFramePayloadLength(MAX_WEBSOCKET_FRAME_BYTES));
    }
}
