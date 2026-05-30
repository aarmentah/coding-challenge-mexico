package com.synapsesai.whatsapp.approval.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.JsonNode;
import com.synapsesai.whatsapp.approval.dto.ApprovalHealthResponse;
import com.synapsesai.whatsapp.approval.dto.WebhookResponse;
import com.synapsesai.whatsapp.approval.model.ApprovalRequest;
import com.synapsesai.whatsapp.approval.model.ApprovalStatus;
import com.synapsesai.whatsapp.approval.properties.ArbitrageTopicProperties;
import com.synapsesai.whatsapp.approval.properties.TradeTopicProperties;
import com.synapsesai.whatsapp.approval.service.ApprovalCache;
import com.synapsesai.whatsapp.approval.service.ApprovalService;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;

/**
 * REST endpoints for approval dashboard and manual operations.
 */
@RestController
@RequestMapping("/approval")
@RequiredArgsConstructor
public class ApprovalController {

    private final ApprovalCache approvalCache;
    private final ApprovalService approvalService;
    private final ArbitrageTopicProperties arbitrageTopicProperties;
    private final TradeTopicProperties tradeTopicProperties;

    @Value("${spring.application.name}")
    private String serviceName;

    @GetMapping("/pending")
    public List<ApprovalRequest> getPending() {
        return approvalCache.getPending();
    }

    @GetMapping("/audit")
    public List<ApprovalRequest> getAudit() {
        return approvalCache.getAll();
    }

    @GetMapping("/audit/{opportunityId}")
    public ResponseEntity<ApprovalRequest> getAuditByOpportunityId(@PathVariable String opportunityId) {
        ApprovalRequest request = approvalCache.getByOpportunityId(opportunityId);
        if (request == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(request);
    }

    @GetMapping("/health")
    public ApprovalHealthResponse getHealth() {
        return new ApprovalHealthResponse(
                serviceName,
                arbitrageTopicProperties.getTopic().getOpportunity(),
                tradeTopicProperties.getTopic().getApproved(),
                tradeTopicProperties.getTopic().getRejected(),
                approvalCache.getPending().size(),
                approvalCache.size(),
                approvalCache.countByStatus(ApprovalStatus.NOTIFIED),
                approvalCache.countByStatus(ApprovalStatus.APPROVED),
                approvalCache.countByStatus(ApprovalStatus.REJECTED),
                approvalCache.countByStatus(ApprovalStatus.EXPIRED),
                approvalCache.countByStatus(ApprovalStatus.FAILED),
                approvalService.getLastOpportunityReceivedAt(),
                approvalService.getLastWebhookReceivedAt());
    }

    @PostMapping("/manual/{opportunityId}/approve")
    public Mono<ResponseEntity<ApprovalRequest>> manualApprove(@PathVariable String opportunityId) {
        return approvalService.manualApprove(opportunityId)
                .then(Mono.fromCallable(() -> approvalCache.getByOpportunityId(opportunityId)))
                .map(request -> request != null
                        ? ResponseEntity.ok(request)
                        : ResponseEntity.notFound().build());
    }

    @PostMapping("/manual/{opportunityId}/reject")
    public Mono<ResponseEntity<ApprovalRequest>> manualReject(@PathVariable String opportunityId) {
        return approvalService.manualReject(opportunityId)
                .then(Mono.fromCallable(() -> approvalCache.getByOpportunityId(opportunityId)))
                .map(request -> request != null
                        ? ResponseEntity.ok(request)
                        : ResponseEntity.notFound().build());
    }

    @PostMapping("/clear")
    public ResponseEntity<Void> clearCache() {
        approvalCache.clear();
        return ResponseEntity.noContent().build();
    }
}
