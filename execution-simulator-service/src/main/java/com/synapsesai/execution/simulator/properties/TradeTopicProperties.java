package com.synapsesai.execution.simulator.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;

import lombok.Getter;
import lombok.Setter;

/**
 * Redis topic for publishing simulated trades.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "trade")
public class TradeTopicProperties {

    @NestedConfigurationProperty
    private final Topic topic = new Topic();

    @Getter
    @Setter
    public static class Topic {

        private String approved = "trade.approved";
        private String rejected = "trade.rejected";
        private String simulated = "trade.simulated";
    }
}
