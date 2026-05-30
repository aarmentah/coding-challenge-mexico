package com.synapsesai.execution.simulator.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;

import lombok.Getter;
import lombok.Setter;

/**
 * Redis topic for incoming arbitrage opportunities.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "arbitrage")
public class ArbitrageTopicProperties {

    @NestedConfigurationProperty
    private final Topic topic = new Topic();

    @Getter
    @Setter
    public static class Topic {

        private String opportunity = "arbitrage.opportunity";
    }
}
