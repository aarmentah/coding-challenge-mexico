package com.synapsesai.marketdata.kraken.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

/**
 * Single ticker entry inside a Kraken v2 ticker snapshot or update payload.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class KrakenTickerData {

    private String symbol;
    private BigDecimal bid;

    @JsonProperty("bid_qty")
    private BigDecimal bidQty;

    private BigDecimal ask;

    @JsonProperty("ask_qty")
    private BigDecimal askQty;
}
