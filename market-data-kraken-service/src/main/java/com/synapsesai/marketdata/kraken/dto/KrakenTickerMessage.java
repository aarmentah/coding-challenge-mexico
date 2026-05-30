package com.synapsesai.marketdata.kraken.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.Data;

/**
 * Kraken v2 WebSocket ticker channel message (snapshot or update).
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class KrakenTickerMessage {

    private String channel;
    private String type;
    private List<KrakenTickerData> data;
}
