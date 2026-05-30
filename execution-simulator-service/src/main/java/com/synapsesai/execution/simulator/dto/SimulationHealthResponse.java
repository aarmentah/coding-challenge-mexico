package com.synapsesai.execution.simulator.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Lightweight health snapshot for ops and the UI.
 */
public record SimulationHealthResponse(
        String service,
        boolean approvalRequired,
        String arbitrageTopic,
        String approvedTopic,
        String rejectedTopic,
        String simulatedTopic,
        List<String> supportedExchanges,
        Map<String, String> quoteAssets,
        long consumedApprovedTrades,
        long consumedRejectedTrades,
        long executedTrades,
        long rejectedTrades,
        Instant lastOpportunityReceivedAt,
        Instant lastTradeSimulatedAt
) {
}
