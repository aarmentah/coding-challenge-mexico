package com.synapsesai.marketdata.coinbase.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

/**
 * Single ticker entry inside a Coinbase ticker snapshot or update payload.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CoinbaseTickerData {

    private String type;

    @JsonProperty("product_id")
    private String productId;

    private String price;

    @JsonProperty("best_bid")
    private BigDecimal bestBid;

    @JsonProperty("best_bid_quantity")
    private BigDecimal bestBidQuantity;

    @JsonProperty("best_ask")
    private BigDecimal bestAsk;

    @JsonProperty("best_ask_quantity")
    private BigDecimal bestAskQuantity;
}
