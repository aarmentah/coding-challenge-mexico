package com.synapsesai.marketdata.binance.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

/**
 * Raw Binance bookTicker WebSocket payload.
 *
 * @see <a href="https://developers.binance.com/docs/binance-spot-api-docs/web-socket-streams#individual-symbol-book-ticker-streams">Binance bookTicker stream</a>
 */
@Data
public class BinanceBookTickerResponse {

    @JsonProperty("u")
    private long updateId;

    @JsonProperty("s")
    private String symbol;

    @JsonProperty("b")
    private String bidPrice;

    @JsonProperty("B")
    private String bidQty;

    @JsonProperty("a")
    private String askPrice;

    @JsonProperty("A")
    private String askQty;
}
