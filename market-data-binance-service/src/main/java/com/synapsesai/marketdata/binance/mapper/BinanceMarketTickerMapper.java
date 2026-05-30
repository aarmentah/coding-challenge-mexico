package com.synapsesai.marketdata.binance.mapper;

import java.math.BigDecimal;
import java.time.Instant;

import org.springframework.stereotype.Component;

import com.synapsesai.marketdata.binance.config.BinanceProperties;
import com.synapsesai.marketdata.binance.dto.BinanceBookTickerResponse;
import com.synapsesai.marketdata.binance.model.MarketTicker;

import lombok.RequiredArgsConstructor;

/**
 * Maps raw Binance bookTicker payloads into the normalized domain model.
 */
@Component
@RequiredArgsConstructor
public class BinanceMarketTickerMapper {

    private final BinanceProperties binanceProperties;

    /**
     * Converts a Binance payload into a normalized ticker with spread and timestamps.
     */
    public MarketTicker toMarketTicker(BinanceBookTickerResponse response) {
        BigDecimal bidPrice = new BigDecimal(response.getBidPrice());
        BigDecimal askPrice = new BigDecimal(response.getAskPrice());
        BigDecimal spread = askPrice.subtract(bidPrice);
        Instant receivedAt = Instant.now();

        // bookTicker stream does not include event time; fallback to receive time
        Instant eventTime = receivedAt;

        return new MarketTicker(
                binanceProperties.getExchange(),
                response.getSymbol(),
                bidPrice,
                new BigDecimal(response.getBidQty()),
                askPrice,
                new BigDecimal(response.getAskQty()),
                spread,
                eventTime,
                receivedAt
        );
    }
}
