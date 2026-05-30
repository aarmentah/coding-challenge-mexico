package com.synapsesai.arbitrage.engine.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Getter;
import lombok.Setter;

/**
 * Externalized configuration for Redis Pub/Sub market data topics.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "market.topic")
public class MarketTopicProperties {

    private String ticker = "market.ticker";
}
