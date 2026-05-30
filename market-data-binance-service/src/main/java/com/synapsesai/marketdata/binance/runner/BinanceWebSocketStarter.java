package com.synapsesai.marketdata.binance.runner;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.synapsesai.marketdata.binance.client.BinanceWebSocketClient;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Starts the Binance WebSocket client when the Spring Boot application is ready.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "binance.websocket", name = "auto-start", havingValue = "true", matchIfMissing = true)
public class BinanceWebSocketStarter implements ApplicationRunner {

    private final BinanceWebSocketClient binanceWebSocketClient;

    @Override
    public void run(ApplicationArguments args) {
        log.info("Initializing Binance market data stream");
        binanceWebSocketClient.connect();
    }
}
