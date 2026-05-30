package com.synapsesai.arbitrage.engine.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.ReactiveRedisConnectionFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;

import com.synapsesai.arbitrage.engine.properties.ArbitrageProperties;
import com.synapsesai.arbitrage.engine.properties.MarketTopicProperties;

/**
 * Reactive Redis configuration for Pub/Sub consumption and publishing.
 */
@Configuration
@EnableConfigurationProperties({MarketTopicProperties.class, ArbitrageProperties.class})
public class RedisConfig {

    @Bean
    public ReactiveStringRedisTemplate reactiveStringRedisTemplate(
            ReactiveRedisConnectionFactory connectionFactory) {
        return new ReactiveStringRedisTemplate(connectionFactory);
    }
}
