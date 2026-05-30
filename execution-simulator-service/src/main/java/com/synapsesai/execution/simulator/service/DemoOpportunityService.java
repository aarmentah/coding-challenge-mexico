package com.synapsesai.execution.simulator.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.synapsesai.execution.simulator.dto.ArbitrageOpportunity;
import com.synapsesai.execution.simulator.dto.DemoOpportunityRequest;
import com.synapsesai.execution.simulator.model.ArbitrageOpportunityStatus;
import com.synapsesai.execution.simulator.model.SimulatedTrade;
import com.synapsesai.execution.simulator.properties.SimulationProperties;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Builds manual arbitrage opportunities for demo and test endpoints.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DemoOpportunityService {

    private static final int MONETARY_SCALE = 8;
    private static final int PERCENT_SCALE = 4;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final SimulationProperties simulationProperties;
    private final SimulationService simulationService;

    /**
     * Completes missing opportunity fields, logs the demo payload, and delegates execution.
     */
    public SimulatedTrade injectOpportunity(DemoOpportunityRequest request) {
        ArbitrageOpportunity opportunity = buildOpportunity(request);

        log.info("""
                [DEMO][OPPORTUNITY]
                Buy: {} {} @ {}
                Sell: {} {} @ {}
                Volume: {}""",
                opportunity.buyExchange(),
                opportunity.buySymbol(),
                opportunity.buyPrice(),
                opportunity.sellExchange(),
                opportunity.sellSymbol(),
                opportunity.sellPrice(),
                opportunity.volume());

        return simulationService.processOpportunity(opportunity);
    }

    private ArbitrageOpportunity buildOpportunity(DemoOpportunityRequest request) {
        String buyExchange = normalizeExchange(request.buyExchange());
        String sellExchange = normalizeExchange(request.sellExchange());
        String baseSymbol = resolveBaseSymbol(request.baseSymbol());
        String buySymbol = resolveSymbol(request.buySymbol(), buyExchange, baseSymbol);
        String sellSymbol = resolveSymbol(request.sellSymbol(), sellExchange, baseSymbol);

        BigDecimal volume = scaleMoney(request.volume());
        BigDecimal buyPrice = scaleMoney(request.buyPrice());
        BigDecimal sellPrice = scaleMoney(request.sellPrice());

        BigDecimal grossProfit = scaleMoney(sellPrice.subtract(buyPrice).multiply(volume));
        BigDecimal grossProfitPercent = calculateGrossProfitPercent(buyPrice, sellPrice);

        BigDecimal buyNotional = scaleMoney(buyPrice.multiply(volume));
        BigDecimal sellNotional = scaleMoney(sellPrice.multiply(volume));

        BigDecimal buyFee = request.buyFee() != null
                ? scaleMoney(request.buyFee())
                : calculateFee(buyExchange, buyNotional);
        BigDecimal sellFee = request.sellFee() != null
                ? scaleMoney(request.sellFee())
                : calculateFee(sellExchange, sellNotional);
        BigDecimal totalFees = request.totalFees() != null
                ? scaleMoney(request.totalFees())
                : scaleMoney(buyFee.add(sellFee));

        BigDecimal netProfit = request.netProfit() != null
                ? scaleMoney(request.netProfit())
                : scaleMoney(grossProfit.subtract(totalFees));
        BigDecimal netProfitPercent = calculateNetProfitPercent(netProfit, buyNotional);

        return new ArbitrageOpportunity(
                UUID.randomUUID().toString(),
                buyExchange,
                sellExchange,
                baseSymbol,
                buySymbol,
                sellSymbol,
                buyPrice,
                sellPrice,
                volume,
                grossProfit,
                grossProfitPercent,
                buyFee,
                sellFee,
                totalFees,
                netProfit,
                netProfitPercent,
                Instant.now(),
                ArbitrageOpportunityStatus.DETECTED);
    }

    private String resolveBaseSymbol(String baseSymbol) {
        if (baseSymbol != null && !baseSymbol.isBlank()) {
            return normalizeAsset(baseSymbol);
        }
        return normalizeAsset(simulationProperties.getBaseSymbol());
    }

    private String resolveSymbol(String symbol, String exchange, String baseSymbol) {
        if (symbol != null && !symbol.isBlank()) {
            return symbol.trim().toUpperCase();
        }
        String quoteAsset = simulationProperties.getQuoteAssets().get(exchange);
        if (quoteAsset == null) {
            throw new IllegalArgumentException("Quote asset not configured for exchange: " + exchange);
        }
        return baseSymbol + normalizeAsset(quoteAsset);
    }

    private BigDecimal calculateFee(String exchange, BigDecimal notional) {
        BigDecimal feeRate = simulationProperties.resolveDemoFee(exchange);
        return scaleMoney(notional.multiply(feeRate));
    }

    private BigDecimal calculateGrossProfitPercent(BigDecimal buyPrice, BigDecimal sellPrice) {
        return sellPrice.subtract(buyPrice)
                .divide(buyPrice, PERCENT_SCALE + 2, ROUNDING)
                .multiply(HUNDRED)
                .setScale(PERCENT_SCALE, ROUNDING);
    }

    private BigDecimal calculateNetProfitPercent(BigDecimal netProfit, BigDecimal buyNotional) {
        if (buyNotional.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(PERCENT_SCALE, ROUNDING);
        }
        return netProfit
                .divide(buyNotional, PERCENT_SCALE + 2, ROUNDING)
                .multiply(HUNDRED)
                .setScale(PERCENT_SCALE, ROUNDING);
    }

    private String normalizeExchange(String exchange) {
        return exchange.trim().toUpperCase();
    }

    private String normalizeAsset(String asset) {
        return asset.trim().toUpperCase();
    }

    private BigDecimal scaleMoney(BigDecimal value) {
        return value.setScale(MONETARY_SCALE, ROUNDING);
    }
}
