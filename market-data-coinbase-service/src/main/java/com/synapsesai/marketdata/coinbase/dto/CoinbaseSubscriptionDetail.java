package com.synapsesai.marketdata.coinbase.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

/**
 * Details of an active WebSocket subscription.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CoinbaseSubscriptionDetail {

    private String type;

    @JsonProperty("product_ids")
    private List<String> productIds;

    private String channel;
}
