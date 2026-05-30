package com.synapsesai.marketdata.coinbase.runner;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.synapsesai.marketdata.coinbase.client.CoinbaseWebSocketClient;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Starts the Coinbase WebSocket client when the Spring Boot application is ready.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "coinbase.websocket", name = "auto-start", havingValue = "true", matchIfMissing = true)
public class CoinbaseWebSocketStarter implements ApplicationRunner {

    private final CoinbaseWebSocketClient coinbaseWebSocketClient;

    @Override
    public void run(ApplicationArguments args) {
        log.info("Initializing Coinbase market data stream");
        coinbaseWebSocketClient.connect();
    }
}
