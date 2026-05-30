package com.synapsesai.whatsapp.approval.dto;

import java.time.Instant;

import com.synapsesai.whatsapp.approval.model.ArbitrageOpportunity;

/**
 * Wrapper payload published when a trade is rejected.
 */
public record RejectedTradePayload(
        ArbitrageOpportunity opportunity,
        String reason,
        Instant rejectedAt
) {
}
