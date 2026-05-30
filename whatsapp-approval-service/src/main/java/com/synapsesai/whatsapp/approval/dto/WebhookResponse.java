package com.synapsesai.whatsapp.approval.dto;

/**
 * Generic webhook processing response.
 */
public record WebhookResponse(
        String status,
        String message,
        String opportunityId
) {
}
