package com.synapsesai.arbitrage.engine.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.synapsesai.arbitrage.engine.dto.MarketTicker;
import com.synapsesai.arbitrage.engine.model.ArbitrageOpportunity;
import com.synapsesai.arbitrage.engine.model.ArbitrageOpportunityStatus;
import com.synapsesai.arbitrage.engine.properties.ArbitrageProperties;
import com.synapsesai.arbitrage.engine.publisher.ArbitrageOpportunityPublisher;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Evaluates cross-exchange arbitrage whenever a new market ticker arrives.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ArbitrageCalculatorService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final int MONETARY_SCALE = 8;
    private static final int PERCENT_SCALE = 4;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    private final MarketTickerCache marketTickerCache;
    private final ArbitrageOpportunityCache arbitrageOpportunityCache;
    private final ArbitrageOpportunityPublisher arbitrageOpportunityPublisher;
    private final OpportunityDeduplicationService opportunityDeduplicationService;
    private final ArbitrageProperties arbitrageProperties;

    private volatile Instant lastTickerReceivedAt;
    private volatile Instant lastOpportunityDetectedAt;

    /**
     * Updates the ticker cache and evaluates arbitrage across all available exchange pairs.
     */
    public void processTicker(MarketTicker ticker) {
        lastTickerReceivedAt = ticker.receivedAt() != null ? ticker.receivedAt() : Instant.now();

        log.info("""
                [TICKER][{}][{}]
                Bid: {}
                Ask: {}""",
                ticker.exchange(),
                ticker.symbol(),
                ticker.bidPrice(),
                ticker.askPrice());

        marketTickerCache.update(ticker);

        if (!marketTickerCache.hasMinimumExchanges()) {
            log.debug("Waiting for tickers from at least two exchanges. Cached: {}",
                    marketTickerCache.getAvailableExchanges());
            return;
        }

        List<MarketTicker> tickers = new ArrayList<>(marketTickerCache.values());

        for (MarketTicker buyTicker : tickers) {
            for (MarketTicker sellTicker : tickers) {
                if (buyTicker.exchange().equals(sellTicker.exchange())) {
                    continue;
                }
                evaluateDirection(buyTicker, sellTicker);
            }
        }
    }

    /**
     * Returns the timestamp of the most recently processed ticker.
     */
    public Instant getLastTickerReceivedAt() {
        return lastTickerReceivedAt;
    }

    /**
     * Returns the timestamp of the most recently detected opportunity.
     */
    public Instant getLastOpportunityDetectedAt() {
        return lastOpportunityDetectedAt;
    }

    private void evaluateDirection(MarketTicker buyTicker, MarketTicker sellTicker) {
        BigDecimal buyPrice = buyTicker.askPrice();
        BigDecimal sellPrice = sellTicker.bidPrice();

        if (sellPrice.compareTo(buyPrice) <= 0) {
            log.debug("No arbitrage spread for {} -> {}: sell {} <= buy {}",
                    buyTicker.exchange(), sellTicker.exchange(), sellPrice, buyPrice);
            return;
        }

        BigDecimal volume = resolveVolume(buyTicker, sellTicker);
        if (volume.compareTo(BigDecimal.ZERO) <= 0) {
            log.debug("Skipping {} -> {}: volume is zero", buyTicker.exchange(), sellTicker.exchange());
            return;
        }

        BigDecimal grossProfit = sellPrice.subtract(buyPrice).multiply(volume);
        if (grossProfit.compareTo(BigDecimal.ZERO) <= 0) {
            log.debug("No gross profit for {} -> {}", buyTicker.exchange(), sellTicker.exchange());
            return;
        }

        BigDecimal buyFeeRate = arbitrageProperties.resolveFee(buyTicker.exchange());
        BigDecimal sellFeeRate = arbitrageProperties.resolveFee(sellTicker.exchange());
        BigDecimal buyNotional = buyPrice.multiply(volume).setScale(MONETARY_SCALE, ROUNDING);

        BigDecimal buyFee = buyNotional.multiply(buyFeeRate).setScale(MONETARY_SCALE, ROUNDING);
        BigDecimal sellFee = sellPrice.multiply(volume).multiply(sellFeeRate).setScale(MONETARY_SCALE, ROUNDING);
        BigDecimal totalFees = buyFee.add(sellFee);
        BigDecimal netProfit = grossProfit.subtract(totalFees).setScale(MONETARY_SCALE, ROUNDING);

        if (netProfit.compareTo(arbitrageProperties.getMinimumNetProfit()) <= 0) {
            log.debug("Net profit {} below minimum {} for {} -> {}",
                    netProfit,
                    arbitrageProperties.getMinimumNetProfit(),
                    buyTicker.exchange(),
                    sellTicker.exchange());
            return;
        }

        if (!opportunityDeduplicationService.shouldPublish(
                buyTicker.exchange(), sellTicker.exchange(), buyPrice, sellPrice)) {
            log.debug("Skipping duplicate opportunity {} -> {} @ {} / {}",
                    buyTicker.exchange(), sellTicker.exchange(), buyPrice, sellPrice);
            return;
        }

        BigDecimal grossProfitPercent = sellPrice.subtract(buyPrice)
                .divide(buyPrice, PERCENT_SCALE + 2, ROUNDING)
                .multiply(HUNDRED)
                .setScale(PERCENT_SCALE, ROUNDING);

        BigDecimal netProfitPercent = netProfit
                .divide(buyNotional, PERCENT_SCALE + 2, ROUNDING)
                .multiply(HUNDRED)
                .setScale(PERCENT_SCALE, ROUNDING);

        ArbitrageOpportunity opportunity = new ArbitrageOpportunity(
                UUID.randomUUID(),
                buyTicker.exchange(),
                sellTicker.exchange(),
                arbitrageProperties.getBaseSymbol(),
                buyTicker.symbol(),
                sellTicker.symbol(),
                buyPrice,
                sellPrice,
                volume.setScale(MONETARY_SCALE, ROUNDING),
                grossProfit.setScale(MONETARY_SCALE, ROUNDING),
                grossProfitPercent,
                buyFee,
                sellFee,
                totalFees.setScale(MONETARY_SCALE, ROUNDING),
                netProfit,
                netProfitPercent,
                Instant.now(),
                ArbitrageOpportunityStatus.DETECTED
        );

        arbitrageOpportunityCache.add(opportunity);
        lastOpportunityDetectedAt = opportunity.detectedAt();

        log.info("""
                [ARBITRAGE][DETECTED]
                Buy: {} {} @ {}
                Sell: {} {} @ {}
                Volume: {}
                Gross Profit: {}
                Fees: {}
                Net Profit: {}""",
                opportunity.buyExchange(),
                opportunity.buySymbol(),
                opportunity.buyPrice(),
                opportunity.sellExchange(),
                opportunity.sellSymbol(),
                opportunity.sellPrice(),
                opportunity.volume(),
                opportunity.grossProfit(),
                opportunity.totalFees(),
                opportunity.netProfit());

        arbitrageOpportunityPublisher.publish(opportunity).subscribe();
    }

    private BigDecimal resolveVolume(MarketTicker buyTicker, MarketTicker sellTicker) {
        BigDecimal askQty = buyTicker.askQty();
        BigDecimal bidQty = sellTicker.bidQty();

        if (isNullOrZero(askQty) || isNullOrZero(bidQty)) {
            return arbitrageProperties.getDefaultVolume();
        }

        return askQty.min(bidQty);
    }

    private boolean isNullOrZero(BigDecimal value) {
        return value == null || value.compareTo(BigDecimal.ZERO) <= 0;
    }
}
