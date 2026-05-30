package com.synapsesai.execution.simulator.mapper;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.synapsesai.execution.simulator.dto.ArbitrageOpportunity;
import com.synapsesai.execution.simulator.dto.RejectedTradePayload;

import lombok.RequiredArgsConstructor;

/**
 * Parses flexible rejected-trade payloads from Redis Pub/Sub.
 */
@Component
@RequiredArgsConstructor
public class RejectedTradePayloadMapper {

    private static final String UNKNOWN_REASON = "UNKNOWN";

    private final ObjectMapper objectMapper;

    /**
     * Supports both wrapped and direct opportunity payloads.
     */
    public ParsedRejectedTrade parse(String payload) throws com.fasterxml.jackson.core.JsonProcessingException {
        JsonNode root = objectMapper.readTree(payload);

        if (root.has("opportunity")) {
            RejectedTradePayload wrapper = objectMapper.readValue(payload, RejectedTradePayload.class);
            String reason = wrapper.reason() != null && !wrapper.reason().isBlank()
                    ? wrapper.reason()
                    : UNKNOWN_REASON;
            return new ParsedRejectedTrade(wrapper.opportunity(), reason);
        }

        ArbitrageOpportunity opportunity = objectMapper.readValue(payload, ArbitrageOpportunity.class);
        return new ParsedRejectedTrade(opportunity, UNKNOWN_REASON);
    }

    public record ParsedRejectedTrade(ArbitrageOpportunity opportunity, String reason) {
    }
}
