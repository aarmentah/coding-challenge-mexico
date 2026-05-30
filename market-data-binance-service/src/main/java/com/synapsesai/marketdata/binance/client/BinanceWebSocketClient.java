package com.synapsesai.marketdata.binance.client;

import java.net.URI;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.client.ReactorNettyWebSocketClient;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.synapsesai.marketdata.binance.config.BinanceProperties;
import com.synapsesai.marketdata.binance.dto.BinanceBookTickerResponse;
import com.synapsesai.marketdata.binance.mapper.BinanceMarketTickerMapper;
import com.synapsesai.marketdata.binance.model.MarketTicker;
import com.synapsesai.marketdata.binance.service.MarketDataCache;
import com.synapsesai.marketdata.binance.service.MarketTickerPublisher;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Maintains a reactive WebSocket connection to Binance and keeps the in-memory cache updated.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BinanceWebSocketClient {

    private final ReactorNettyWebSocketClient webSocketClient;
    private final ObjectMapper objectMapper;
    private final MarketDataCache marketDataCache;
    private final MarketTickerPublisher marketTickerPublisher;
    private final BinanceProperties binanceProperties;
    private final BinanceMarketTickerMapper marketTickerMapper;

    private final AtomicBoolean connected = new AtomicBoolean(false);
    private final AtomicInteger reconnectAttempt = new AtomicInteger(0);

    private volatile Disposable connectionSubscription;

    /**
     * Opens the WebSocket stream and reconnects automatically with exponential backoff.
     */
    public void connect() {
        if (connectionSubscription != null && !connectionSubscription.isDisposed()) {
            log.warn("Binance WebSocket connection is already active");
            return;
        }

        URI websocketUri = URI.create(binanceProperties.getWebsocket().getUrl());
        log.info("Starting Binance WebSocket connection to {}", websocketUri);

        connectionSubscription = Flux.defer(() -> openConnection(websocketUri)
                        .onErrorResume(error -> {
                            connected.set(false);
                            log.error("Failed to connect to Binance WebSocket at {}", websocketUri, error);
                            return Mono.empty();
                        }))
                .repeatWhen(completed -> completed.concatMap(signal -> {
                    connected.set(false);
                    long delayMs = calculateBackoffDelay(reconnectAttempt.getAndIncrement());
                    log.warn("Binance WebSocket disconnected, reconnecting in {}ms", delayMs);
                    return Mono.delay(Duration.ofMillis(delayMs));
                }))
                .subscribe(
                        null,
                        error -> log.error("Binance WebSocket connection terminated unexpectedly", error));
    }

    /**
     * Indicates whether the client currently has an active WebSocket session.
     */
    public boolean isConnected() {
        return connected.get();
    }

    private Mono<Void> openConnection(URI websocketUri) {
        return webSocketClient.execute(websocketUri, session -> {
                    connected.set(true);
                    reconnectAttempt.set(0);
                    log.info("Connected to Binance WebSocket: {}", websocketUri);

                    return session.receive()
                            .map(WebSocketMessage::getPayloadAsText)
                            .doOnNext(this::handleMessage)
                            .doOnError(error ->
                                    log.error("Error while receiving Binance WebSocket messages", error))
                            .doFinally(signal -> connected.set(false))
                            .then();
                });
    }

    private void handleMessage(String payload) {
        try {
            BinanceBookTickerResponse response = objectMapper.readValue(payload, BinanceBookTickerResponse.class);
            MarketTicker ticker = marketTickerMapper.toMarketTicker(response);
            marketDataCache.update(ticker);
            marketTickerPublisher.publish(ticker)
                    .doOnError(error ->
                            log.error("Error publishing ticker to Redis", error))
                    .onErrorComplete()
                    .subscribe();
            logTicker(ticker);
        } catch (Exception exception) {
            // Invalid payloads must not crash the stream
            log.warn("Unable to parse Binance bookTicker payload: {}", payload, exception);
        }
    }

    private long calculateBackoffDelay(int attempt) {
        long initialDelayMs = binanceProperties.getReconnect().getInitialDelayMs();
        long maxDelayMs = binanceProperties.getReconnect().getMaxDelayMs();
        long exponentialDelay = initialDelayMs * (1L << Math.min(attempt, 20));
        return Math.min(exponentialDelay, maxDelayMs);
    }

    private void logTicker(MarketTicker ticker) {
        log.info("""
                [{}][{}]
                Bid: {}
                Ask: {}
                BidQty: {}
                AskQty: {}
                Spread: {}""",
                ticker.exchange(),
                ticker.symbol(),
                ticker.bidPrice().toPlainString(),
                ticker.askPrice().toPlainString(),
                ticker.bidQty().toPlainString(),
                ticker.askQty().toPlainString(),
                ticker.spread().toPlainString());
    }
}
