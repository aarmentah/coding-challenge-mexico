package com.synapsesai.execution.simulator.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Request payload for setting an absolute wallet balance.
 */
public record WalletUpdateRequest(
        @NotBlank String exchange,
        @NotBlank String asset,
        @NotNull @PositiveOrZero BigDecimal balance
) {
}
