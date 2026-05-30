package com.synapsesai.arbitrage.engine.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Represents a detected cross-exchange arbitrage opportunity.
 */
public record ArbitrageOpportunity(
        UUID id,
        String buyExchange,
        String sellExchange,
        String baseSymbol,
        String buySymbol,
        String sellSymbol,
        BigDecimal buyPrice,
        BigDecimal sellPrice,
        BigDecimal volume,
        BigDecimal grossProfit,
        BigDecimal grossProfitPercent,
        BigDecimal buyFee,
        BigDecimal sellFee,
        BigDecimal totalFees,
        BigDecimal netProfit,
        BigDecimal netProfitPercent,
        Instant detectedAt,
        ArbitrageOpportunityStatus status
) {
}
