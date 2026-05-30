package com.synapsesai.execution.simulator.dto;

import java.time.Instant;

/**
 * Response payload after a full simulation reset.
 */
public record ResetResponse(
        String status,
        Instant timestamp
) {
}
