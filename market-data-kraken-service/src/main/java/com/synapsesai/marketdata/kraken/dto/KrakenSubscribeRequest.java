package com.synapsesai.marketdata.kraken.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Outbound Kraken v2 WebSocket subscription request.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class KrakenSubscribeRequest {

    private String method;
    private Params params;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Params {

        private String channel;
        private List<String> symbol;
    }
}
