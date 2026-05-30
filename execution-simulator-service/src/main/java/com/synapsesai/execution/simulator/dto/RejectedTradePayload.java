package com.synapsesai.execution.simulator.dto;

import java.time.Instant;

import com.synapsesai.execution.simulator.dto.ArbitrageOpportunity;

/**
 * Wrapper payload published when a trade is rejected by the approval service.
 */
public record RejectedTradePayload(
        ArbitrageOpportunity opportunity,
        String reason,
        Instant rejectedAt
) {
}
