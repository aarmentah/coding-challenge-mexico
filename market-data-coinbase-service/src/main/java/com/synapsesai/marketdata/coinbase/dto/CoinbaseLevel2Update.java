package com.synapsesai.marketdata.coinbase.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

/**
 * Single price level update inside a level2 snapshot or patch.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CoinbaseLevel2Update {

    private String side;

    @JsonProperty("event_time")
    private String eventTime;

    @JsonProperty("price_level")
    private String priceLevel;

    @JsonProperty("new_quantity")
    private String newQuantity;
}
