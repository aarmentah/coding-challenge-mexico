package com.synapsesai.marketdata.coinbase.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Getter;
import lombok.Setter;

/**
 * Externalized configuration for Redis Pub/Sub topics.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "market.topic")
public class MarketTopicProperties {

    private String ticker = "market.ticker";
}
