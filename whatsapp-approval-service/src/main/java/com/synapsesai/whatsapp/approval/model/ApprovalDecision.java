package com.synapsesai.whatsapp.approval.model;

import java.time.Instant;

/**
 * Parsed approval or rejection decision extracted from a webhook payload.
 */
public record ApprovalDecision(
        String opportunityId,
        DecisionType decision,
        String responseText,
        String phoneNumber,
        Instant receivedAt
) {
}
