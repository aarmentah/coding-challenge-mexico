package com.synapsesai.marketdata.coinbase.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

/**
 * Heartbeat event payload; ignored for market data processing.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CoinbaseHeartbeatEvent {

    @JsonProperty("current_time")
    private String currentTime;

    @JsonProperty("heartbeat_counter")
    private String heartbeatCounter;
}
