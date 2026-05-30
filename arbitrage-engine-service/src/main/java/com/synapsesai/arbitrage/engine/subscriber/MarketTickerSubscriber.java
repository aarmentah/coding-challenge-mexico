package com.synapsesai.arbitrage.engine.subscriber;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.ReactiveSubscription;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.synapsesai.arbitrage.engine.dto.MarketTicker;
import com.synapsesai.arbitrage.engine.properties.MarketTopicProperties;
import com.synapsesai.arbitrage.engine.service.ArbitrageCalculatorService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.util.retry.Retry;

import java.time.Duration;

/**
 * Subscribes to normalized market ticker events from Redis Pub/Sub.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "arbitrage.redis-subscriber.enabled", havingValue = "true", matchIfMissing = true)
public class MarketTickerSubscriber implements ApplicationRunner {

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final MarketTopicProperties marketTopicProperties;
    private final ArbitrageCalculatorService arbitrageCalculatorService;

    @Override
    public void run(ApplicationArguments args) {
        String topic = marketTopicProperties.getTicker();
        log.info("Subscribing to Redis topic: {}", topic);

        redisTemplate.listenToChannel(topic)
                .map(ReactiveSubscription.Message::getMessage)
                .doOnNext(this::handleMessage)
                .doOnError(error -> log.error("Redis subscription error on topic {}", topic, error))
                .retryWhen(Retry.backoff(1_000_000, Duration.ofSeconds(1))
                        .maxBackoff(Duration.ofSeconds(30))
                        .doBeforeRetry(retrySignal -> log.warn(
                                "Retrying Redis subscription to topic {} (attempt={})",
                                topic,
                                retrySignal.totalRetries() + 1)))
                .subscribe();
    }

    private void handleMessage(String payload) {
        try {
            MarketTicker ticker = objectMapper.readValue(payload, MarketTicker.class);
            arbitrageCalculatorService.processTicker(ticker);
        } catch (Exception exception) {
            log.error("Failed to process market ticker payload: {}", payload, exception);
        }
    }
}
