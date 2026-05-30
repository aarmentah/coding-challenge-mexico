package com.synapsesai.execution.simulator.publisher;

import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.synapsesai.execution.simulator.model.SimulatedTrade;
import com.synapsesai.execution.simulator.properties.TradeTopicProperties;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Publishes simulated trades to Redis Pub/Sub.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SimulatedTradePublisher {

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final TradeTopicProperties tradeTopicProperties;

    /**
     * Serializes the trade to JSON and publishes it to the configured Redis topic.
     */
    public Mono<Long> publish(SimulatedTrade trade) {
        String topic = tradeTopicProperties.getTopic().getSimulated();

        return Mono.fromCallable(() -> objectMapper.writeValueAsString(trade))
                .flatMap(payload -> redisTemplate.convertAndSend(topic, payload))
                .doOnSuccess(subscriberCount -> log.debug(
                        "Published simulated trade {} to topic {} (subscribers={})",
                        trade.id(),
                        topic,
                        subscriberCount))
                .doOnError(error -> log.error(
                        "Failed to publish simulated trade {} to topic {}",
                        trade.id(),
                        topic,
                        error))
                .onErrorMap(JsonProcessingException.class,
                        error -> new IllegalStateException("Unable to serialize SimulatedTrade to JSON", error));
    }
}
