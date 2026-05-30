package com.synapsesai.whatsapp.approval.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.stereotype.Service;

import com.synapsesai.whatsapp.approval.model.ApprovalRequest;
import com.synapsesai.whatsapp.approval.model.ApprovalStatus;

/**
 * In-memory cache for approval requests keyed by opportunity id.
 */
@Service
public class ApprovalCache {

    private final ConcurrentMap<String, ApprovalRequest> requestsByOpportunityId = new ConcurrentHashMap<>();

    public void save(ApprovalRequest request) {
        requestsByOpportunityId.put(request.getOpportunityId(), request);
    }

    public ApprovalRequest getByOpportunityId(String opportunityId) {
        return requestsByOpportunityId.get(opportunityId);
    }

    public List<ApprovalRequest> getAll() {
        return new ArrayList<>(requestsByOpportunityId.values());
    }

    public List<ApprovalRequest> getPending() {
        return requestsByOpportunityId.values().stream()
                .filter(request -> request.getStatus() == ApprovalStatus.WAITING_APPROVAL
                        || request.getStatus() == ApprovalStatus.NOTIFIED)
                .toList();
    }

    public void updateStatus(String opportunityId, ApprovalStatus status) {
        ApprovalRequest request = requestsByOpportunityId.get(opportunityId);
        if (request != null) {
            request.setStatus(status);
            request.setUpdatedAt(Instant.now());
        }
    }

    public void clear() {
        requestsByOpportunityId.clear();
    }

    public int size() {
        return requestsByOpportunityId.size();
    }

    public long countByStatus(ApprovalStatus status) {
        return requestsByOpportunityId.values().stream()
                .filter(request -> request.getStatus() == status)
                .count();
    }
}
