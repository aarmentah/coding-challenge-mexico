package com.synapsesai.whatsapp.approval.model;

/**
 * Lifecycle status for a WhatsApp approval request.
 */
public enum ApprovalStatus {
    WAITING_APPROVAL,
    NOTIFIED,
    APPROVED,
    REJECTED,
    EXPIRED,
    FAILED
}
