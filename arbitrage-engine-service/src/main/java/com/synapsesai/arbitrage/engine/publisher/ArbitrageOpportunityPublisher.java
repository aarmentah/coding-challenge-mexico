package com.synapsesai.arbitrage.engine.publisher;

import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.synapsesai.arbitrage.engine.model.ArbitrageOpportunity;
import com.synapsesai.arbitrage.engine.properties.ArbitrageProperties;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Publishes detected arbitrage opportunities to Redis Pub/Sub.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ArbitrageOpportunityPublisher {

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final ArbitrageProperties arbitrageProperties;

    /**
     * Serializes the opportunity to JSON and publishes it to the configured Redis topic.
     */
    public Mono<Long> publish(ArbitrageOpportunity opportunity) {
        String topic = arbitrageProperties.getTopic().getOpportunity();

        return Mono.fromCallable(() -> objectMapper.writeValueAsString(opportunity))
                .flatMap(payload -> redisTemplate.convertAndSend(topic, payload))
                .doOnSuccess(subscriberCount -> log.debug(
                        "Published arbitrage opportunity {} to topic {} (subscribers={})",
                        opportunity.id(),
                        topic,
                        subscriberCount))
                .doOnError(error -> log.error(
                        "Failed to publish arbitrage opportunity {} to topic {}",
                        opportunity.id(),
                        topic,
                        error))
                .onErrorMap(JsonProcessingException.class,
                        error -> new IllegalStateException("Unable to serialize ArbitrageOpportunity to JSON", error));
    }
}
