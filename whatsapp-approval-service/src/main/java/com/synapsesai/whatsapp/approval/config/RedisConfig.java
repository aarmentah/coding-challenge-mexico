package com.synapsesai.whatsapp.approval.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.ReactiveRedisConnectionFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.web.reactive.function.client.WebClient;

import com.synapsesai.whatsapp.approval.properties.ApprovalProperties;
import com.synapsesai.whatsapp.approval.properties.ArbitrageTopicProperties;
import com.synapsesai.whatsapp.approval.properties.EvolutionProperties;
import com.synapsesai.whatsapp.approval.properties.TradeTopicProperties;

/**
 * Reactive Redis and WebClient configuration.
 */
@Configuration
@EnableConfigurationProperties({
        ArbitrageTopicProperties.class,
        TradeTopicProperties.class,
        ApprovalProperties.class,
        EvolutionProperties.class
})
public class RedisConfig {

    @Bean
    public ReactiveStringRedisTemplate reactiveStringRedisTemplate(
            ReactiveRedisConnectionFactory connectionFactory) {
        return new ReactiveStringRedisTemplate(connectionFactory);
    }

    @Bean
    public WebClient evolutionWebClient(EvolutionProperties evolutionProperties) {
        return WebClient.builder()
                .baseUrl(evolutionProperties.getBaseUrl())
                .build();
    }
}
