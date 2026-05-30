package com.synapsesai.execution.simulator.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Request payload for debiting funds from a wallet.
 */
public record WalletWithdrawRequest(
        @NotBlank String exchange,
        @NotBlank String asset,
        @NotNull @Positive BigDecimal amount
) {
}
