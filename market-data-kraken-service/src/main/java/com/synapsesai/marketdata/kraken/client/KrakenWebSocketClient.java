package com.synapsesai.marketdata.kraken.client;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.client.ReactorNettyWebSocketClient;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.synapsesai.marketdata.kraken.config.KrakenProperties;
import com.synapsesai.marketdata.kraken.dto.KrakenSubscribeRequest;
import com.synapsesai.marketdata.kraken.dto.KrakenTickerData;
import com.synapsesai.marketdata.kraken.dto.KrakenTickerMessage;
import com.synapsesai.marketdata.kraken.mapper.KrakenMarketTickerMapper;
import com.synapsesai.marketdata.kraken.model.MarketTicker;
import com.synapsesai.marketdata.kraken.service.MarketDataCache;
import com.synapsesai.marketdata.kraken.service.MarketTickerPublisher;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Maintains a reactive WebSocket connection to Kraken and keeps the in-memory cache updated.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KrakenWebSocketClient {

    private static final String TICKER_CHANNEL = "ticker";
    private static final String TYPE_SNAPSHOT = "snapshot";
    private static final String TYPE_UPDATE = "update";

    private final ReactorNettyWebSocketClient webSocketClient;
    private final ObjectMapper objectMapper;
    private final MarketDataCache marketDataCache;
    private final MarketTickerPublisher marketTickerPublisher;
    private final KrakenProperties krakenProperties;
    private final KrakenMarketTickerMapper marketTickerMapper;

    private final AtomicBoolean connected = new AtomicBoolean(false);
    private final AtomicInteger reconnectAttempt = new AtomicInteger(0);

    private volatile Disposable connectionSubscription;

    /**
     * Opens the WebSocket stream and reconnects automatically with exponential backoff.
     */
    public void connect() {
        if (connectionSubscription != null && !connectionSubscription.isDisposed()) {
            log.warn("Kraken WebSocket connection is already active");
            return;
        }

        URI websocketUri = URI.create(krakenProperties.getWebsocket().getUrl());
        log.info("Starting Kraken WebSocket connection to {}", websocketUri);

        connectionSubscription = Flux.defer(() -> openConnection(websocketUri)
                        .onErrorResume(error -> {
                            connected.set(false);
                            log.error("Failed to connect to Kraken WebSocket at {}", websocketUri, error);
                            return Mono.empty();
                        }))
                .repeatWhen(completed -> completed.concatMap(signal -> {
                    connected.set(false);
                    long delayMs = calculateBackoffDelay(reconnectAttempt.getAndIncrement());
                    log.warn("Kraken WebSocket disconnected, reconnecting in {}ms", delayMs);
                    return Mono.delay(Duration.ofMillis(delayMs));
                }))
                .subscribe(
                        null,
                        error -> log.error("Kraken WebSocket connection terminated unexpectedly", error));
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
                    log.info("Connected to Kraken WebSocket: {}", websocketUri);

                    String subscribePayload = buildSubscribePayload();
                    log.info("Sending Kraken subscription: {}", subscribePayload);

                    return session.send(Mono.just(session.textMessage(subscribePayload)))
                            .thenMany(session.receive()
                                    .map(WebSocketMessage::getPayloadAsText)
                                    .doOnNext(this::handleMessage)
                                    .doOnError(error ->
                                            log.error("Error while receiving Kraken WebSocket messages", error))
                                    .doFinally(signal -> connected.set(false)))
                            .then();
                });
    }

    private String buildSubscribePayload() {
        try {
            KrakenSubscribeRequest request = new KrakenSubscribeRequest(
                    "subscribe",
                    new KrakenSubscribeRequest.Params(
                            TICKER_CHANNEL,
                            List.of(krakenProperties.getSymbol())));
            return objectMapper.writeValueAsString(request);
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to build Kraken subscription payload", exception);
        }
    }

    private void handleMessage(String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            if (!isTickerMarketData(root)) {
                return;
            }

            KrakenTickerMessage message = objectMapper.treeToValue(root, KrakenTickerMessage.class);
            if (message.getData() == null || message.getData().isEmpty()) {
                log.debug("Kraken ticker message without data, ignoring");
                return;
            }

            for (KrakenTickerData data : message.getData()) {
                if (data.getBid() == null || data.getAsk() == null) {
                    continue;
                }
                MarketTicker ticker = marketTickerMapper.toMarketTicker(data);
                marketDataCache.update(ticker);
                marketTickerPublisher.publish(ticker)
                        .doOnSuccess(count ->
                                log.debug("[PUBLISHED][KRAKEN][{}] Topic: market.ticker Subscribers: {}",
                                        ticker.symbol(), count))
                        .doOnError(error ->
                                log.error("Error publishing Kraken ticker to Redis", error))
                        .onErrorComplete()
                        .subscribe();
                logTicker(ticker);
            }
        } catch (Exception exception) {
            // Invalid payloads must not crash the stream
            log.warn("Unable to parse Kraken ticker payload: {}", payload, exception);
        }
    }

    private boolean isTickerMarketData(JsonNode root) {
        if (root == null || !root.isObject()) {
            return false;
        }

        if (root.has("method")) {
            // Subscription acknowledgements and control responses
            return false;
        }

        JsonNode channelNode = root.get("channel");
        if (channelNode == null || !channelNode.isTextual()) {
            return false;
        }

        String channel = channelNode.asText();
        if ("heartbeat".equals(channel) || "status".equals(channel)) {
            return false;
        }

        if (!TICKER_CHANNEL.equals(channel)) {
            return false;
        }

        JsonNode typeNode = root.get("type");
        if (typeNode == null || !typeNode.isTextual()) {
            return false;
        }

        String type = typeNode.asText();
        return TYPE_SNAPSHOT.equals(type) || TYPE_UPDATE.equals(type);
    }

    private long calculateBackoffDelay(int attempt) {
        long initialDelayMs = krakenProperties.getReconnect().getInitialDelayMs();
        long maxDelayMs = krakenProperties.getReconnect().getMaxDelayMs();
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
