package com.synapsesai.execution.simulator.dto;

import java.util.List;

import com.synapsesai.execution.simulator.model.SimulatedTrade;
import com.synapsesai.execution.simulator.model.WalletBalance;

/**
 * Combined dashboard payload optimized for the UI.
 */
public record DashboardResponse(
        List<WalletBalance> wallets,
        PnlSummary pnl,
        List<SimulatedTrade> lastTrades,
        DashboardSummary summary
) {
}
