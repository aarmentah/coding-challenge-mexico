package com.synapsesai.execution.simulator.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Aggregated profit and loss metrics for simulated trades.
 */
public record PnlSummary(
        int totalTrades,
        int executedTrades,
        int rejectedTrades,
        BigDecimal totalGrossProfit,
        BigDecimal totalFees,
        BigDecimal totalNetProfit,
        BigDecimal winRate,
        Instant updatedAt
) {
}
