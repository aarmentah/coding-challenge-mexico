package com.synapsesai.execution.simulator.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Result of simulating an arbitrage trade against in-memory wallets.
 */
public record SimulatedTrade(
        UUID id,
        String opportunityId,
        String buyExchange,
        String sellExchange,
        String baseSymbol,
        String buyQuoteAsset,
        String sellQuoteAsset,
        BigDecimal volume,
        BigDecimal buyPrice,
        BigDecimal sellPrice,
        BigDecimal buyGrossCost,
        BigDecimal sellGrossIncome,
        BigDecimal buyFee,
        BigDecimal sellFee,
        BigDecimal totalFees,
        BigDecimal netProfit,
        BigDecimal netProfitPercent,
        Instant executedAt,
        SimulatedTradeStatus status,
        String reason
) {
}
