package com.synapsesai.marketdata.coinbase.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.Data;

/**
 * Event block inside a Coinbase ticker or ticker_batch message.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CoinbaseTickerEvent {

    private String type;
    private List<CoinbaseTickerData> tickers;
}
