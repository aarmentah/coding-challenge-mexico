package com.synapsesai.execution.simulator.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Current balance for a single asset on an exchange.
 */
public record WalletBalance(
        String exchange,
        String asset,
        BigDecimal balance,
        Instant updatedAt
) {
}
