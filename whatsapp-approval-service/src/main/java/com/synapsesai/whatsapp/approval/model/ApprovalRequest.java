package com.synapsesai.whatsapp.approval.model;

import java.time.Instant;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * In-memory audit record for a WhatsApp approval workflow.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApprovalRequest {

    private String id;
    private String opportunityId;
    private ArbitrageOpportunity opportunity;
    private ApprovalStatus status;
    private String messageSent;
    private String phoneNumber;
    private Instant sentAt;
    private Instant respondedAt;
    private Instant expiresAt;
    private String responseText;
    private String rejectionReason;
    private Instant createdAt;
    private Instant updatedAt;
}
