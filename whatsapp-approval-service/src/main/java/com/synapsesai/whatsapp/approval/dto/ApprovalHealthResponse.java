package com.synapsesai.whatsapp.approval.dto;

import java.time.Instant;

/**
 * Health and metrics response for the approval dashboard.
 */
public record ApprovalHealthResponse(
        String service,
        String subscribedTopic,
        String approvedTopic,
        String rejectedTopic,
        long pendingApprovals,
        long totalApprovals,
        long notified,
        long approved,
        long rejected,
        long expired,
        long failed,
        Instant lastOpportunityReceivedAt,
        Instant lastWebhookReceivedAt
) {
}
