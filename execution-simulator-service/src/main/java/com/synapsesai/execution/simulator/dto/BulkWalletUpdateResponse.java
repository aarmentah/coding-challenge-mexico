package com.synapsesai.execution.simulator.dto;

import java.util.List;

import com.synapsesai.execution.simulator.model.WalletBalance;

/**
 * Response payload after a bulk wallet update operation.
 */
public record BulkWalletUpdateResponse(
        List<WalletBalance> updatedWallets
) {
}
