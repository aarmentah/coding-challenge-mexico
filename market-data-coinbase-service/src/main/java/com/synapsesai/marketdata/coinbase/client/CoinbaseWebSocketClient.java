package com.synapsesai.marketdata.coinbase.client;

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
import com.synapsesai.marketdata.coinbase.dto.CoinbaseLevel2Event;
import com.synapsesai.marketdata.coinbase.dto.CoinbaseLevel2Message;
import com.synapsesai.marketdata.coinbase.dto.CoinbaseSubscribeRequest;
import com.synapsesai.marketdata.coinbase.dto.CoinbaseTickerData;
import com.synapsesai.marketdata.coinbase.dto.CoinbaseTickerEvent;
import com.synapsesai.marketdata.coinbase.dto.CoinbaseTickerMessage;
import com.synapsesai.marketdata.coinbase.mapper.CoinbaseMarketTickerMapper;
import com.synapsesai.marketdata.coinbase.model.MarketTicker;
import com.synapsesai.marketdata.coinbase.properties.CoinbaseProperties;
import com.synapsesai.marketdata.coinbase.service.CoinbaseLevel2Book;
import com.synapsesai.marketdata.coinbase.service.MarketDataCache;
import com.synapsesai.marketdata.coinbase.service.MarketTickerPublisher;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Maintains a reactive WebSocket connection to Coinbase Advanced Trade and keeps
 * the in-memory cache updated.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CoinbaseWebSocketClient {

    private static final String CHANNEL_TICKER = "ticker";
    private static final String CHANNEL_TICKER_BATCH = "ticker_batch";
    private static final String CHANNEL_HEARTBEATS = "heartbeats";
    private static final String CHANNEL_SUBSCRIPTIONS = "subscriptions";
    private static final String CHANNEL_STATUS = "status";
    private static final String CHANNEL_LEVEL2 = "l2_data";

    private final ReactorNettyWebSocketClient webSocketClient;
    private final ObjectMapper objectMapper;
    private final MarketDataCache marketDataCache;
    private final MarketTickerPublisher marketTickerPublisher;
    private final CoinbaseProperties coinbaseProperties;
    private final CoinbaseMarketTickerMapper marketTickerMapper;
    private final CoinbaseLevel2Book level2Book;

    private final AtomicBoolean connected = new AtomicBoolean(false);
    private final AtomicInteger reconnectAttempt = new AtomicInteger(0);
    private final AtomicBoolean level2Subscribed = new AtomicBoolean(false);

    private volatile Disposable connectionSubscription;

    /**
     * Opens the WebSocket stream and reconnects automatically with exponential backoff.
     */
    public void connect() {
        if (connectionSubscription != null && !connectionSubscription.isDisposed()) {
            log.warn("Coinbase WebSocket connection is already active");
            return;
        }

        URI websocketUri = URI.create(coinbaseProperties.getWebsocket().getUrl());
        log.info("Starting Coinbase WebSocket connection to {}", websocketUri);

        connectionSubscription = Flux.defer(() -> openConnection(websocketUri)
                        .onErrorResume(error -> {
                            connected.set(false);
                            log.error("Failed to connect to Coinbase WebSocket at {}", websocketUri, error);
                            return Mono.empty();
                        }))
                .repeatWhen(completed -> completed.concatMap(signal -> {
                    connected.set(false);
                    level2Subscribed.set(false);
                    level2Book.clear();
                    long delayMs = calculateBackoffDelay(reconnectAttempt.getAndIncrement());
                    log.warn("Coinbase WebSocket disconnected, reconnecting in {}ms", delayMs);
                    return Mono.delay(Duration.ofMillis(delayMs));
                }))
                .subscribe(
                        null,
                        error -> log.error("Coinbase WebSocket connection terminated unexpectedly", error));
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
                    log.info("Connected to Coinbase WebSocket: {}", websocketUri);

                    List<String> subscribePayloads = buildSubscribePayloads();
                    subscribePayloads.forEach(payload -> log.info("Sending Coinbase subscription: {}", payload));

                    Flux<WebSocketMessage> outbound = Flux.fromIterable(subscribePayloads)
                            .map(session::textMessage);

                    return session.send(outbound)
                            .thenMany(session.receive()
                                    .map(WebSocketMessage::getPayloadAsText)
                                    .doOnNext(this::handleMessage)
                                    .doOnError(error ->
                                            log.error("Error while receiving Coinbase WebSocket messages", error))
                                    .doFinally(signal -> connected.set(false)))
                            .then();
                });
    }

    private List<String> buildSubscribePayloads() {
        String productId = coinbaseProperties.getProductId();
        String channel = coinbaseProperties.getChannel();

        try {
            String tickerSubscribe = objectMapper.writeValueAsString(
                    new CoinbaseSubscribeRequest("subscribe", List.of(productId), channel));
            String heartbeatsSubscribe = objectMapper.writeValueAsString(
                    new CoinbaseSubscribeRequest("subscribe", List.of(productId), CHANNEL_HEARTBEATS));

            if (CHANNEL_TICKER_BATCH.equals(channel)) {
                // ticker_batch omits best bid/ask; level2 maintains the order book fallback.
                String level2Subscribe = objectMapper.writeValueAsString(
                        new CoinbaseSubscribeRequest("subscribe", List.of(productId), "level2"));
                return List.of(tickerSubscribe, heartbeatsSubscribe, level2Subscribe);
            }

            return List.of(tickerSubscribe, heartbeatsSubscribe);
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to build Coinbase subscription payloads", exception);
        }
    }

    private void handleMessage(String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            if (root == null || !root.isObject()) {
                return;
            }

            String channel = root.path("channel").asText(null);
            if (channel == null) {
                log.debug("Ignoring Coinbase message without channel: {}", payload);
                return;
            }

            switch (channel) {
                case CHANNEL_HEARTBEATS, CHANNEL_SUBSCRIPTIONS, CHANNEL_STATUS -> {
                    log.debug("Ignoring Coinbase control message on channel {}", channel);
                }
                case CHANNEL_TICKER, CHANNEL_TICKER_BATCH -> handleTickerMessage(payload);
                case CHANNEL_LEVEL2 -> handleLevel2Message(payload);
                default -> log.debug("Ignoring unsupported Coinbase channel {}: {}", channel, payload);
            }
        } catch (Exception exception) {
            log.warn("Unable to parse Coinbase WebSocket payload: {}", payload, exception);
        }
    }

    private void handleTickerMessage(String payload) {
        try {
            CoinbaseTickerMessage message = objectMapper.readValue(payload, CoinbaseTickerMessage.class);
            if (message.getEvents() == null || message.getEvents().isEmpty()) {
                return;
            }

            for (CoinbaseTickerEvent event : message.getEvents()) {
                if (event.getTickers() == null) {
                    continue;
                }
                for (CoinbaseTickerData tickerData : event.getTickers()) {
                    if (!isConfiguredProduct(tickerData.getProductId())) {
                        continue;
                    }

                    if (hasBestBidAsk(tickerData)) {
                        publishTicker(marketTickerMapper.toMarketTicker(tickerData, message.getTimestamp()));
                        continue;
                    }

                    maybeSubscribeLevel2Fallback(tickerData);
                    publishFromLevel2Book(message.getTimestamp());
                }
            }
        } catch (Exception exception) {
            log.warn("Unable to parse Coinbase ticker payload: {}", payload, exception);
        }
    }

    private void handleLevel2Message(String payload) {
        try {
            CoinbaseLevel2Message message = objectMapper.readValue(payload, CoinbaseLevel2Message.class);
            if (message.getEvents() == null) {
                return;
            }

            for (CoinbaseLevel2Event event : message.getEvents()) {
                if (!isConfiguredProduct(event.getProductId())) {
                    continue;
                }
                level2Book.apply(event);

                if (CHANNEL_TICKER_BATCH.equals(coinbaseProperties.getChannel())
                        || level2Subscribed.get()) {
                    publishFromLevel2Book(message.getTimestamp());
                }
            }
        } catch (Exception exception) {
            log.warn("Unable to parse Coinbase level2 payload: {}", payload, exception);
        }
    }

    private void maybeSubscribeLevel2Fallback(CoinbaseTickerData tickerData) {
        if (level2Subscribed.compareAndSet(false, true)) {
            log.info("Coinbase ticker payload missing best bid/ask for {}, level2 fallback is active",
                    tickerData.getProductId());
        }
    }

    private void publishFromLevel2Book(String messageTimestamp) {
        level2Book.getBestBidAsk(coinbaseProperties.getProductId())
                .ifPresent(bestBidAsk -> publishTicker(
                        marketTickerMapper.fromLevel2Book(bestBidAsk, messageTimestamp)));
    }

    private boolean hasBestBidAsk(CoinbaseTickerData tickerData) {
        return tickerData.getBestBid() != null && tickerData.getBestAsk() != null;
    }

    private boolean isConfiguredProduct(String productId) {
        return coinbaseProperties.getProductId().equalsIgnoreCase(productId);
    }

    private void publishTicker(MarketTicker ticker) {
        marketDataCache.update(ticker);
        marketTickerPublisher.publish(ticker)
                .onErrorComplete()
                .subscribe();
        logTicker(ticker);
    }

    private long calculateBackoffDelay(int attempt) {
        long initialDelayMs = coinbaseProperties.getReconnect().getInitialDelayMs();
        long maxDelayMs = coinbaseProperties.getReconnect().getMaxDelayMs();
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
