package com.synapsesai.marketdata.binance.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.synapsesai.marketdata.binance.client.BinanceWebSocketClient;
import com.synapsesai.marketdata.binance.config.BinanceProperties;
import com.synapsesai.marketdata.binance.dto.HealthResponse;
import com.synapsesai.marketdata.binance.model.MarketTicker;
import com.synapsesai.marketdata.binance.service.MarketDataCache;
import com.synapsesai.marketdata.binance.service.MarketTickerPublisher;

import lombok.RequiredArgsConstructor;

/**
 * REST endpoints exposing the latest in-memory market tickers.
 */
@RestController
@RequestMapping("/market-data")
@RequiredArgsConstructor
public class MarketDataController {

    private final MarketDataCache marketDataCache;
    private final MarketTickerPublisher marketTickerPublisher;
    private final BinanceWebSocketClient binanceWebSocketClient;
    private final BinanceProperties binanceProperties;

    @Value("${spring.application.name}")
    private String serviceName;

    /**
     * Returns all latest tickers currently stored in memory.
     */
    @GetMapping("/latest")
    public Iterable<MarketTicker> getLatestTickers() {
        return marketDataCache.getAll();
    }

    /**
     * Returns the latest ticker for a specific exchange and symbol.
     */
    @GetMapping("/latest/{exchange}/{symbol}")
    public ResponseEntity<MarketTicker> getLatestTicker(
            @PathVariable String exchange,
            @PathVariable String symbol) {
        return marketDataCache.get(exchange, symbol)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * Returns a lightweight health snapshot for ops and downstream services.
     */
    @GetMapping("/health")
    public HealthResponse getHealth() {
        return new HealthResponse(
                serviceName,
                binanceProperties.getExchange(),
                binanceWebSocketClient.isConnected(),
                marketDataCache.size(),
                marketDataCache.getLastUpdateAt().orElse(null),
                marketTickerPublisher.isRedisConnected(),
                marketTickerPublisher.getLastPublishedAt(),
                marketTickerPublisher.getPublishedMessages()
        );
    }
}
