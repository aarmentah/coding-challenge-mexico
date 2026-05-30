package com.synapsesai.marketdata.coinbase.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

/**
 * Coinbase level2 channel message (wire channel name is {@code l2_data}).
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CoinbaseLevel2Message {

    private String channel;

    @JsonProperty("client_id")
    private String clientId;

    private String timestamp;

    @JsonProperty("sequence_num")
    private Long sequenceNum;

    private List<CoinbaseLevel2Event> events;
}
