package com.synapsesai.whatsapp.approval.publisher;

import java.time.Instant;

import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.synapsesai.whatsapp.approval.dto.RejectedTradePayload;
import com.synapsesai.whatsapp.approval.model.ArbitrageOpportunity;
import com.synapsesai.whatsapp.approval.properties.TradeTopicProperties;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Publishes approved and rejected trade decisions to Redis Pub/Sub.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TradeDecisionPublisher {

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final TradeTopicProperties tradeTopicProperties;

    public Mono<Long> publishApproved(ArbitrageOpportunity opportunity) {
        String topic = tradeTopicProperties.getTopic().getApproved();

        return Mono.fromCallable(() -> objectMapper.writeValueAsString(opportunity))
                .flatMap(payload -> redisTemplate.convertAndSend(topic, payload))
                .doOnSuccess(subscriberCount -> log.debug(
                        "Published approved trade {} to topic {} (subscribers={})",
                        opportunity.id(),
                        topic,
                        subscriberCount))
                .doOnError(error -> log.error(
                        "Failed to publish approved trade {} to topic {}",
                        opportunity.id(),
                        topic,
                        error))
                .onErrorMap(JsonProcessingException.class,
                        error -> new IllegalStateException("Unable to serialize approved opportunity to JSON", error));
    }

    public Mono<Long> publishRejected(ArbitrageOpportunity opportunity, String reason) {
        String topic = tradeTopicProperties.getTopic().getRejected();
        RejectedTradePayload payload = new RejectedTradePayload(opportunity, reason, Instant.now());

        return Mono.fromCallable(() -> objectMapper.writeValueAsString(payload))
                .flatMap(json -> redisTemplate.convertAndSend(topic, json))
                .doOnSuccess(subscriberCount -> log.debug(
                        "Published rejected trade {} to topic {} (subscribers={}) reason={}",
                        opportunity.id(),
                        topic,
                        subscriberCount,
                        reason))
                .doOnError(error -> log.error(
                        "Failed to publish rejected trade {} to topic {}",
                        opportunity.id(),
                        topic,
                        error))
                .onErrorMap(JsonProcessingException.class,
                        error -> new IllegalStateException("Unable to serialize rejected opportunity to JSON", error));
    }
}
