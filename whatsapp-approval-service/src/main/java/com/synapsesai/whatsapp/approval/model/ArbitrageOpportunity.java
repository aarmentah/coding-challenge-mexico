package com.synapsesai.whatsapp.approval.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Arbitrage opportunity payload published by arbitrage-engine-service.
 */
public record ArbitrageOpportunity(
        String id,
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
