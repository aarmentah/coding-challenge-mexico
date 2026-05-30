package com.synapsesai.marketdata.coinbase.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

/**
 * Level2 snapshot or update event for a single product.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CoinbaseLevel2Event {

    private String type;

    @JsonProperty("product_id")
    private String productId;

    private List<CoinbaseLevel2Update> updates;
}
