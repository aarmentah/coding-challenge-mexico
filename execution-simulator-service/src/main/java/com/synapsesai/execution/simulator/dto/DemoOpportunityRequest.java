package com.synapsesai.execution.simulator.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Request payload for injecting a manual arbitrage opportunity into the simulator.
 */
public record DemoOpportunityRequest(
        @NotBlank String buyExchange,
        @NotBlank String sellExchange,
        String baseSymbol,
        String buySymbol,
        String sellSymbol,
        @NotNull @Positive BigDecimal buyPrice,
        @NotNull @Positive BigDecimal sellPrice,
        @NotNull @Positive BigDecimal volume,
        BigDecimal buyFee,
        BigDecimal sellFee,
        BigDecimal totalFees,
        BigDecimal netProfit
) {

    @JsonIgnore
    @AssertTrue(message = "buyExchange must differ from sellExchange")
    public boolean isValidExchangePair() {
        if (buyExchange == null || sellExchange == null) {
            return true;
        }
        return !buyExchange.trim().equalsIgnoreCase(sellExchange.trim());
    }
}
