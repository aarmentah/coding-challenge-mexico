package com.synapsesai.marketdata.coinbase.service;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.synapsesai.marketdata.coinbase.config.MarketTopicProperties;
import com.synapsesai.marketdata.coinbase.model.MarketTicker;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Publishes normalized market tickers to Redis Pub/Sub.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketTickerPublisher {

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final MarketTopicProperties marketTopicProperties;

    private final AtomicLong publishedMessages = new AtomicLong();
    private final AtomicBoolean redisConnected = new AtomicBoolean(false);
    private volatile Instant lastPublishedAt;

    /**
     * Serializes the ticker to JSON and publishes it to the configured Redis topic.
     */
    public Mono<Long> publish(MarketTicker ticker) {
        String topic = marketTopicProperties.getTicker();

        return Mono.fromCallable(() -> objectMapper.writeValueAsString(ticker))
                .flatMap(payload -> redisTemplate.convertAndSend(topic, payload))
                .doOnSuccess(subscriberCount -> {
                    publishedMessages.incrementAndGet();
                    lastPublishedAt = Instant.now();
                    redisConnected.set(true);
                    log.info("""
                            [PUBLISHED][{}][{}]
                            Topic: {}""",
                            ticker.exchange(),
                            ticker.symbol(),
                            topic);
                })
                .doOnError(error -> {
                    redisConnected.set(false);
                    log.error("Error publishing Coinbase ticker to Redis topic {}", topic, error);
                })
                .onErrorMap(JsonProcessingException.class,
                        error -> new IllegalStateException("Unable to serialize MarketTicker to JSON", error));
    }

    /**
     * Returns whether Redis responded successfully to a ping.
     */
    public boolean isRedisConnected() {
        try {
            Boolean connected = redisTemplate.getConnectionFactory()
                    .getReactiveConnection()
                    .ping()
                    .map(response -> "PONG".equalsIgnoreCase(response))
                    .timeout(Duration.ofSeconds(2))
                    .onErrorReturn(false)
                    .block();
            redisConnected.set(Boolean.TRUE.equals(connected));
        } catch (Exception exception) {
            redisConnected.set(false);
        }
        return redisConnected.get();
    }

    /**
     * Returns the timestamp of the most recent successful publish.
     */
    public Instant getLastPublishedAt() {
        return lastPublishedAt;
    }

    /**
     * Returns the total number of successfully published messages.
     */
    public long getPublishedMessages() {
        return publishedMessages.get();
    }
}
