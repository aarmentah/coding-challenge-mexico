package com.synapsesai.execution.simulator.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.ReactiveRedisConnectionFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;

import com.synapsesai.execution.simulator.properties.ArbitrageTopicProperties;
import com.synapsesai.execution.simulator.properties.SimulationProperties;
import com.synapsesai.execution.simulator.properties.TradeTopicProperties;

/**
 * Reactive Redis configuration for Pub/Sub consumption and publishing.
 */
@Configuration
@EnableConfigurationProperties({
        ArbitrageTopicProperties.class,
        TradeTopicProperties.class,
        SimulationProperties.class
})
public class RedisConfig {

    @Bean
    public ReactiveStringRedisTemplate reactiveStringRedisTemplate(
            ReactiveRedisConnectionFactory connectionFactory) {
        return new ReactiveStringRedisTemplate(connectionFactory);
    }
}
