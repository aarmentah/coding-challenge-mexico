package com.synapsesai.whatsapp.approval.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.JsonNode;
import com.synapsesai.whatsapp.approval.dto.WebhookResponse;
import com.synapsesai.whatsapp.approval.service.ApprovalService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Receives Evolution API webhook callbacks for WhatsApp responses.
 */
@Slf4j
@RestController
@RequestMapping("/webhook")
@RequiredArgsConstructor
public class EvolutionWebhookController {

    private final ApprovalService approvalService;

    @PostMapping("/evolution")
    public Mono<ResponseEntity<WebhookResponse>> handleWebhook(@RequestBody JsonNode payload) {
        log.debug("Received Evolution webhook payload");

        return approvalService.handleWebhook(payload)
                .map(ResponseEntity::ok)
                .onErrorResume(error -> {
                    log.error("Failed to process Evolution webhook", error);
                    return Mono.just(ResponseEntity.internalServerError()
                            .body(new WebhookResponse("ERROR", "Internal processing error", null)));
                });
    }
}
