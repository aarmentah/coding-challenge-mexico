package com.synapsesai.marketdata.coinbase.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

/**
 * Top-level Coinbase WebSocket message wrapper shared by ticker and ticker_batch channels.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CoinbaseTickerMessage {

    private String channel;

    @JsonProperty("client_id")
    private String clientId;

    private String timestamp;

    @JsonProperty("sequence_num")
    private Long sequenceNum;

    private List<CoinbaseTickerEvent> events;
}
