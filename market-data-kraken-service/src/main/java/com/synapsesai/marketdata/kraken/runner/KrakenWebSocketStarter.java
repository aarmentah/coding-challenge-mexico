package com.synapsesai.marketdata.kraken.runner;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.synapsesai.marketdata.kraken.client.KrakenWebSocketClient;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Starts the Kraken WebSocket client when the Spring Boot application is ready.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "kraken.websocket", name = "auto-start", havingValue = "true", matchIfMissing = true)
public class KrakenWebSocketStarter implements ApplicationRunner {

    private final KrakenWebSocketClient krakenWebSocketClient;

    @Override
    public void run(ApplicationArguments args) {
        log.info("Initializing Kraken market data stream");
        krakenWebSocketClient.connect();
    }
}
