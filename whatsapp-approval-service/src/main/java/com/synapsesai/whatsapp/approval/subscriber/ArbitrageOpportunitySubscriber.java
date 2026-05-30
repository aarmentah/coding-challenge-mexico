package com.synapsesai.whatsapp.approval.subscriber;

import java.time.Duration;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.ReactiveSubscription;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.synapsesai.whatsapp.approval.model.ArbitrageOpportunity;
import com.synapsesai.whatsapp.approval.properties.ArbitrageTopicProperties;
import com.synapsesai.whatsapp.approval.service.ApprovalService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.util.retry.Retry;

/**
 * Subscribes to arbitrage opportunity events from Redis Pub/Sub.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "arbitrage.redis-subscriber.enabled", havingValue = "true", matchIfMissing = true)
public class ArbitrageOpportunitySubscriber implements ApplicationRunner {

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final ArbitrageTopicProperties arbitrageTopicProperties;
    private final ApprovalService approvalService;

    @Override
    public void run(ApplicationArguments args) {
        String topic = arbitrageTopicProperties.getTopic().getOpportunity();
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
            ArbitrageOpportunity opportunity = objectMapper.readValue(payload, ArbitrageOpportunity.class);
            approvalService.handleOpportunity(opportunity).subscribe();
        } catch (Exception exception) {
            log.error("Failed to process arbitrage opportunity payload: {}", payload, exception);
        }
    }
}
