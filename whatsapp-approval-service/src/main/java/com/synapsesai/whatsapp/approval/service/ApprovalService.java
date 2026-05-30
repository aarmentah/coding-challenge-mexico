package com.synapsesai.whatsapp.approval.service;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.synapsesai.whatsapp.approval.client.EvolutionApiClient;
import com.synapsesai.whatsapp.approval.dto.WebhookResponse;
import com.synapsesai.whatsapp.approval.mapper.WebhookPayloadMapper;
import com.synapsesai.whatsapp.approval.model.ApprovalDecision;
import com.synapsesai.whatsapp.approval.model.ApprovalRequest;
import com.synapsesai.whatsapp.approval.model.ApprovalStatus;
import com.synapsesai.whatsapp.approval.model.ArbitrageOpportunity;
import com.synapsesai.whatsapp.approval.model.DecisionType;
import com.synapsesai.whatsapp.approval.properties.ApprovalProperties;
import com.synapsesai.whatsapp.approval.publisher.TradeDecisionPublisher;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Orchestrates the WhatsApp approval workflow for arbitrage opportunities.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApprovalService {

    private static final String REASON_USER_REJECTED = "USER_REJECTED";
    private static final String REASON_EXPIRED = "EXPIRED";
    private static final String REASON_MANUAL_REJECT = "MANUAL_REJECT";

    private final ApprovalCache approvalCache;
    private final ApprovalProperties approvalProperties;
    private final EvolutionApiClient evolutionApiClient;
    private final TradeDecisionPublisher tradeDecisionPublisher;
    private final WebhookPayloadMapper webhookPayloadMapper;

    private final AtomicReference<Instant> lastOpportunityReceivedAt = new AtomicReference<>();
    private final AtomicReference<Instant> lastWebhookReceivedAt = new AtomicReference<>();

    /**
     * Creates an approval request and sends a WhatsApp notification.
     */
    public Mono<Void> handleOpportunity(ArbitrageOpportunity opportunity) {
        return Mono.fromRunnable(() -> {
            lastOpportunityReceivedAt.set(Instant.now());

            log.info(
                    """
                    [APPROVAL][OPPORTUNITY_RECEIVED]
                    Opportunity: {}
                    Buy: {}
                    Sell: {}
                    Net Profit: {}
                    """,
                    opportunity.id(),
                    opportunity.buyExchange(),
                    opportunity.sellExchange(),
                    opportunity.netProfit());
        }).then(Mono.defer(() -> {
            ApprovalRequest existing = approvalCache.getByOpportunityId(opportunity.id());
            if (existing != null && isTerminalStatus(existing.getStatus())) {
                log.info("Opportunity {} already processed with status {}", opportunity.id(), existing.getStatus());
                return Mono.empty();
            }

            Instant now = Instant.now();
            ApprovalRequest request = ApprovalRequest.builder()
                    .id(UUID.randomUUID().toString())
                    .opportunityId(opportunity.id())
                    .opportunity(opportunity)
                    .status(ApprovalStatus.WAITING_APPROVAL)
                    .phoneNumber(approvalProperties.getAuthorizedPhone())
                    .expiresAt(now.plusSeconds(approvalProperties.getExpirationMinutes() * 60L))
                    .createdAt(now)
                    .updatedAt(now)
                    .build();

            approvalCache.save(request);

            return evolutionApiClient.sendApprovalMessage(request)
                    .flatMap(sent -> {
                        if (Boolean.TRUE.equals(sent)) {
                            request.setStatus(ApprovalStatus.NOTIFIED);
                            request.setSentAt(Instant.now());
                            request.setUpdatedAt(Instant.now());
                            approvalCache.save(request);
                            return Mono.empty();
                        }

                        request.setStatus(ApprovalStatus.FAILED);
                        request.setUpdatedAt(Instant.now());
                        approvalCache.save(request);
                        return Mono.empty();
                    });
        })).then();
    }

    /**
     * Processes an Evolution API webhook payload.
     */
    public Mono<WebhookResponse> handleWebhook(JsonNode payload) {
        lastWebhookReceivedAt.set(Instant.now());
        Instant receivedAt = Instant.now();
        ApprovalDecision decision = webhookPayloadMapper.parseDecision(payload, receivedAt);

        if (decision.decision() == DecisionType.UNKNOWN) {
            log.info("Webhook message ignored: unrecognized response format");
            return Mono.just(new WebhookResponse("IGNORED", "Unrecognized response format", decision.opportunityId()));
        }

        if (!isAuthorizedPhone(decision.phoneNumber())) {
            log.warn("Webhook ignored: unauthorized phone {}", maskPhone(decision.phoneNumber()));
            return Mono.just(new WebhookResponse("UNAUTHORIZED", "Phone number not authorized", decision.opportunityId()));
        }

        ApprovalRequest request = approvalCache.getByOpportunityId(decision.opportunityId());
        if (request == null) {
            return Mono.just(new WebhookResponse("NOT_FOUND", "Opportunity not found", decision.opportunityId()));
        }

        if (isExpired(request)) {
            return expireRequest(request)
                    .thenReturn(new WebhookResponse("EXPIRED", "Opportunity expired", decision.opportunityId()));
        }

        return switch (decision.decision()) {
            case APPROVED -> approve(
                    decision.opportunityId(),
                    decision.responseText(),
                    decision.phoneNumber(),
                    "WHATSAPP")
                    .thenReturn(new WebhookResponse("APPROVED", "Opportunity approved", decision.opportunityId()));
            case REJECTED -> reject(
                    decision.opportunityId(),
                    REASON_USER_REJECTED,
                    decision.responseText(),
                    decision.phoneNumber())
                    .thenReturn(new WebhookResponse("REJECTED", "Opportunity rejected", decision.opportunityId()));
            case UNKNOWN -> Mono.just(new WebhookResponse("IGNORED", "Unrecognized response format", decision.opportunityId()));
        };
    }

    public Mono<Void> approve(String opportunityId, String responseText, String phoneNumber) {
        return approve(opportunityId, responseText, phoneNumber, "WHATSAPP");
    }

    /**
     * Approves an opportunity and publishes it to the approved trade topic.
     */
    public Mono<Void> approve(String opportunityId, String responseText, String phoneNumber, String source) {
        return Mono.defer(() -> {
            ApprovalRequest request = approvalCache.getByOpportunityId(opportunityId);
            if (request == null) {
                return Mono.empty();
            }

            if (request.getStatus() == ApprovalStatus.APPROVED) {
                return Mono.empty();
            }

            if (request.getStatus() == ApprovalStatus.REJECTED
                    || request.getStatus() == ApprovalStatus.EXPIRED) {
                log.info("Cannot approve opportunity {} with status {}", opportunityId, request.getStatus());
                return Mono.empty();
            }

            if (isExpired(request)) {
                return expireRequest(request);
            }

            Instant now = Instant.now();
            request.setStatus(ApprovalStatus.APPROVED);
            request.setResponseText(responseText);
            request.setPhoneNumber(phoneNumber != null ? phoneNumber : request.getPhoneNumber());
            request.setRespondedAt(now);
            request.setUpdatedAt(now);
            approvalCache.save(request);

            log.info(
                    """
                    [APPROVAL][APPROVED]
                    Opportunity: {}
                    Source: {}
                    """,
                    opportunityId,
                    source);

            return tradeDecisionPublisher.publishApproved(request.getOpportunity()).then();
        });
    }

    /**
     * Rejects an opportunity and publishes it to the rejected trade topic.
     */
    public Mono<Void> reject(String opportunityId, String reason, String responseText, String phoneNumber) {
        return Mono.defer(() -> {
            ApprovalRequest request = approvalCache.getByOpportunityId(opportunityId);
            if (request == null) {
                return Mono.empty();
            }

            if (request.getStatus() == ApprovalStatus.APPROVED) {
                log.info("Cannot reject already approved opportunity {}", opportunityId);
                return Mono.empty();
            }

            if (request.getStatus() == ApprovalStatus.REJECTED
                    || request.getStatus() == ApprovalStatus.EXPIRED) {
                return Mono.empty();
            }

            Instant now = Instant.now();
            request.setStatus(ApprovalStatus.REJECTED);
            request.setRejectionReason(reason);
            request.setResponseText(responseText);
            request.setPhoneNumber(phoneNumber != null ? phoneNumber : request.getPhoneNumber());
            request.setRespondedAt(now);
            request.setUpdatedAt(now);
            approvalCache.save(request);

            log.info(
                    """
                    [APPROVAL][REJECTED]
                    Opportunity: {}
                    Reason: {}
                    """,
                    opportunityId,
                    reason);

            return tradeDecisionPublisher.publishRejected(request.getOpportunity(), reason).then();
        });
    }

    /**
     * Manually approves an opportunity without WhatsApp interaction.
     */
    public Mono<Void> manualApprove(String opportunityId) {
        return approve(opportunityId, "MANUAL_APPROVAL", approvalProperties.getAuthorizedPhone(), "MANUAL");
    }

    /**
     * Manually rejects an opportunity without WhatsApp interaction.
     */
    public Mono<Void> manualReject(String opportunityId) {
        return reject(opportunityId, REASON_MANUAL_REJECT, "MANUAL_REJECTION", approvalProperties.getAuthorizedPhone());
    }

    /**
     * Marks expired pending requests and publishes rejection events.
     */
    @Scheduled(fixedRate = 30_000)
    public void expireOldRequests() {
        Instant now = Instant.now();

        approvalCache.getPending().stream()
                .filter(request -> request.getExpiresAt() != null && request.getExpiresAt().isBefore(now))
                .forEach(request -> expireRequest(request).subscribe());
    }

    public Instant getLastOpportunityReceivedAt() {
        return lastOpportunityReceivedAt.get();
    }

    public Instant getLastWebhookReceivedAt() {
        return lastWebhookReceivedAt.get();
    }

    private Mono<Void> expireRequest(ApprovalRequest request) {
        if (request.getStatus() == ApprovalStatus.EXPIRED
                || request.getStatus() == ApprovalStatus.APPROVED
                || request.getStatus() == ApprovalStatus.REJECTED) {
            return Mono.empty();
        }

        request.setStatus(ApprovalStatus.EXPIRED);
        request.setRejectionReason(REASON_EXPIRED);
        request.setUpdatedAt(Instant.now());
        approvalCache.save(request);

        log.info(
                """
                [APPROVAL][EXPIRED]
                Opportunity: {}
                """,
                request.getOpportunityId());

        return tradeDecisionPublisher.publishRejected(request.getOpportunity(), REASON_EXPIRED).then();
    }

    private boolean isExpired(ApprovalRequest request) {
        return request.getExpiresAt() != null && Instant.now().isAfter(request.getExpiresAt());
    }

    private boolean isTerminalStatus(ApprovalStatus status) {
        return status == ApprovalStatus.APPROVED
                || status == ApprovalStatus.REJECTED
                || status == ApprovalStatus.EXPIRED;
    }

    private boolean isAuthorizedPhone(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.isBlank()) {
            return false;
        }

        String normalizedIncoming = normalizePhone(phoneNumber);
        String normalizedAuthorized = normalizePhone(approvalProperties.getAuthorizedPhone());
        if (normalizedIncoming.equals(normalizedAuthorized)) {
            return true;
        }
        // WhatsApp MX: 521555... vs 52555... — comparar últimos 10 dígitos nacionales
        return nationalSuffix(normalizedIncoming).equals(nationalSuffix(normalizedAuthorized));
    }

    private String nationalSuffix(String phone) {
        if (phone.length() >= 10) {
            return phone.substring(phone.length() - 10);
        }
        return phone;
    }

    private String normalizePhone(String phone) {
        return phone.replaceAll("[^0-9]", "");
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 4) {
            return "****";
        }
        return "****" + phone.substring(phone.length() - 4);
    }
}
