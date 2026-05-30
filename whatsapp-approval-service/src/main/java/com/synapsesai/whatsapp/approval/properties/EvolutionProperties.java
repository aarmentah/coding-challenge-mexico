package com.synapsesai.whatsapp.approval.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;

import lombok.Getter;
import lombok.Setter;

/**
 * Evolution API client configuration.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "evolution")
public class EvolutionProperties {

    private String baseUrl = "http://localhost:8080";
    private String instanceName = "crypto-arbitrage";
    private String apiKey = "CHANGE_ME";

    @NestedConfigurationProperty
    private final Endpoints endpoints = new Endpoints();

    @Getter
    @Setter
    public static class Endpoints {

        private String sendMessage = "/message/sendText/{instanceName}";
    }
}
