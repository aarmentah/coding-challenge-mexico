package com.synapsesai.execution.simulator.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * High-level dashboard metrics for the UI.
 */
public record DashboardSummary(
        BigDecimal totalWalletValueUsd,
        long activeOpportunities,
        int executedTrades,
        int rejectedTrades,
        BigDecimal winRate,
        Instant updatedAt
) {
}
