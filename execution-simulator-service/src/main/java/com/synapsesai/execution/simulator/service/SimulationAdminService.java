package com.synapsesai.execution.simulator.service;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;

import com.synapsesai.execution.simulator.dto.DashboardResponse;
import com.synapsesai.execution.simulator.dto.DashboardSummary;
import com.synapsesai.execution.simulator.dto.PnlSummary;
import com.synapsesai.execution.simulator.dto.ResetResponse;
import com.synapsesai.execution.simulator.model.SimulatedTrade;
import com.synapsesai.execution.simulator.model.WalletBalance;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Orchestrates dashboard aggregation and administrative simulation operations.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SimulationAdminService {

    private static final int DASHBOARD_TRADE_LIMIT = 20;

    private final TradeCache tradeCache;
    private final WalletService walletService;
    private final PnlService pnlService;
    private final SimulationService simulationService;

    /**
     * Builds the unified dashboard payload for the UI.
     */
    public DashboardResponse buildDashboard() {
        var wallets = walletService.getAllBalances();
        var lastTrades = tradeCache.getLastTrades(DASHBOARD_TRADE_LIMIT);
        var pnl = pnlService.getSummary();
        var summary = buildSummary(wallets, lastTrades, pnl);

        return new DashboardResponse(wallets, pnl, lastTrades, summary);
    }

    /**
     * Clears trades, resets wallets, and restores simulation metrics.
     */
    public ResetResponse resetSimulation() {
        tradeCache.clear();
        pnlService.reset();
        walletService.reset();
        simulationService.resetMetrics();

        log.info("""
                [SIMULATION][RESET]
                All wallets, trades and metrics were reset""");

        return new ResetResponse("RESET_COMPLETED", Instant.now());
    }

    private DashboardSummary buildSummary(
            List<WalletBalance> wallets,
            List<SimulatedTrade> lastTrades,
            PnlSummary pnl) {
        return new DashboardSummary(
                walletService.calculateTotalWalletValueUsd(wallets, lastTrades),
                simulationService.getConsumedApprovedTrades() + simulationService.getConsumedRejectedTrades(),
                pnl.executedTrades(),
                pnl.rejectedTrades(),
                pnl.winRate(),
                Instant.now());
    }
}
