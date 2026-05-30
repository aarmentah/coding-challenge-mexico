package com.synapsesai.whatsapp.approval.dto;

/**
 * Evolution API send text message request body.
 */
public record EvolutionSendMessageRequest(
        String number,
        String text
) {
}
