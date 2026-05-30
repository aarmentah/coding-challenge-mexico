package com.synapsesai.whatsapp.approval.mapper;

import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.synapsesai.whatsapp.approval.model.ApprovalDecision;
import com.synapsesai.whatsapp.approval.model.DecisionType;

import lombok.extern.slf4j.Slf4j;

/**
 * Extracts sender, message text, and approval decisions from Evolution API webhook payloads.
 */
@Slf4j
@Component
public class WebhookPayloadMapper {

    private static final Pattern APPROVE_PATTERN = Pattern.compile(
            "^(?:SI|SÍ|YES|Y)\\s+(.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern REJECT_PATTERN = Pattern.compile(
            "^(?:NO|N|REJECT)\\s+(.+)$",
            Pattern.CASE_INSENSITIVE);

    /**
     * Parses flexible Evolution API webhook payloads.
     */
    public ApprovalDecision parseDecision(JsonNode payload, Instant fallbackReceivedAt) {
        String phoneNumber = extractPhoneNumber(payload);
        String responseText = extractMessageText(payload);
        Instant receivedAt = extractTimestamp(payload).orElse(fallbackReceivedAt);

        if (responseText == null || responseText.isBlank()) {
            return new ApprovalDecision(null, DecisionType.UNKNOWN, responseText, phoneNumber, receivedAt);
        }

        String normalizedText = responseText.trim();
        DecisionType decision = DecisionType.UNKNOWN;
        String opportunityId = null;

        Matcher approveMatcher = APPROVE_PATTERN.matcher(normalizedText);
        Matcher rejectMatcher = REJECT_PATTERN.matcher(normalizedText);

        if (approveMatcher.matches()) {
            decision = DecisionType.APPROVED;
            opportunityId = approveMatcher.group(1).trim();
        } else if (rejectMatcher.matches()) {
            decision = DecisionType.REJECTED;
            opportunityId = rejectMatcher.group(1).trim();
        }

        return new ApprovalDecision(opportunityId, decision, normalizedText, phoneNumber, receivedAt);
    }

    private String extractPhoneNumber(JsonNode payload) {
        String[] paths = {
                "data.key.remoteJid",
                "data.key.participant",
                "key.remoteJid",
                "sender",
                "from",
                "data.sender",
                "data.from"
        };

        for (String path : paths) {
            String value = readTextAtPath(payload, path);
            if (value != null && !value.isBlank()) {
                return normalizePhoneNumber(value);
            }
        }
        return null;
    }

    private String extractMessageText(JsonNode payload) {
        String[] paths = {
                "data.message.conversation",
                "data.message.extendedTextMessage.text",
                "message.conversation",
                "message.extendedTextMessage.text",
                "text",
                "body",
                "data.text",
                "data.body"
        };

        for (String path : paths) {
            String value = readTextAtPath(payload, path);
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }

    private java.util.Optional<Instant> extractTimestamp(JsonNode payload) {
        String[] paths = {
                "data.messageTimestamp",
                "messageTimestamp",
                "timestamp",
                "data.timestamp"
        };

        for (String path : paths) {
            JsonNode node = readNodeAtPath(payload, path);
            if (node == null || node.isNull()) {
                continue;
            }
            if (node.isNumber()) {
                long epoch = node.asLong();
                if (String.valueOf(epoch).length() <= 10) {
                    return java.util.Optional.of(Instant.ofEpochSecond(epoch));
                }
                return java.util.Optional.of(Instant.ofEpochMilli(epoch));
            }
            if (node.isTextual()) {
                try {
                    return java.util.Optional.of(Instant.parse(node.asText()));
                } catch (Exception exception) {
                    log.debug("Unable to parse webhook timestamp at path {}: {}", path, node.asText());
                }
            }
        }
        return java.util.Optional.empty();
    }

    private String readTextAtPath(JsonNode payload, String path) {
        JsonNode node = readNodeAtPath(payload, path);
        if (node == null || node.isNull()) {
            return null;
        }
        return node.asText(null);
    }

    private JsonNode readNodeAtPath(JsonNode payload, String path) {
        if (payload == null) {
            return null;
        }

        JsonNode current = payload;
        for (String segment : path.split("\\.")) {
            if (current == null || current.isNull()) {
                return null;
            }
            current = current.get(segment);
        }
        return current;
    }

    private String normalizePhoneNumber(String rawPhone) {
        String digits = rawPhone.replaceAll("[^0-9]", "");
        if (digits.isBlank()) {
            return rawPhone;
        }
        return digits;
    }
}
