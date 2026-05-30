package com.synapsesai.whatsapp.approval.client;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import com.synapsesai.whatsapp.approval.dto.EvolutionSendMessageRequest;
import com.synapsesai.whatsapp.approval.mapper.ApprovalMessageMapper;
import com.synapsesai.whatsapp.approval.model.ApprovalRequest;
import com.synapsesai.whatsapp.approval.properties.ApprovalProperties;
import com.synapsesai.whatsapp.approval.properties.EvolutionProperties;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Reactive client for Evolution API WhatsApp messaging.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EvolutionApiClient {

    private final WebClient evolutionWebClient;
    private final EvolutionProperties evolutionProperties;
    private final ApprovalProperties approvalProperties;
    private final ApprovalMessageMapper approvalMessageMapper;

    /**
     * Sends an approval notification via WhatsApp and returns whether the call succeeded.
     */
    public Mono<Boolean> sendApprovalMessage(ApprovalRequest request) {
        String message = approvalMessageMapper.buildApprovalMessage(request);
        request.setMessageSent(message);

        EvolutionSendMessageRequest body = new EvolutionSendMessageRequest(
                approvalProperties.getAuthorizedPhone(),
                message);

        String endpoint = evolutionProperties.getEndpoints().getSendMessage()
                .replace("{instanceName}", evolutionProperties.getInstanceName());

        return evolutionWebClient.post()
                .uri(endpoint)
                .header("apikey", evolutionProperties.getApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .retrieve()
                .bodyToMono(String.class)
                .doOnNext(response -> log.info(
                        "Evolution API response for opportunity {}: {}",
                        request.getOpportunityId(),
                        response))
                .thenReturn(true)
                .doOnSuccess(success -> log.info(
                        "[WHATSAPP][SENT]\nOpportunity: {}\nPhone: {}",
                        request.getOpportunityId(),
                        approvalProperties.getAuthorizedPhone()))
                .onErrorResume(error -> {
                    log.error(
                            "Failed to send WhatsApp message for opportunity {}",
                            request.getOpportunityId(),
                            error);
                    return Mono.just(false);
                });
    }
}
