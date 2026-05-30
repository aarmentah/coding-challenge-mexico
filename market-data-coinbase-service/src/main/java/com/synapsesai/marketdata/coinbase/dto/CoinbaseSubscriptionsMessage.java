package com.synapsesai.marketdata.coinbase.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

/**
 * Coinbase subscription acknowledgement message.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CoinbaseSubscriptionsMessage {

    private String channel;

    @JsonProperty("client_id")
    private String clientId;

    private String timestamp;

    @JsonProperty("sequence_num")
    private Long sequenceNum;

    private List<CoinbaseSubscriptionEvent> events;
}
