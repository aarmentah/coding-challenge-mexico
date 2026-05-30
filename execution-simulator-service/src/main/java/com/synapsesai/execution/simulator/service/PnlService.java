package com.synapsesai.execution.simulator.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;

import com.synapsesai.execution.simulator.dto.PnlSummary;
import com.synapsesai.execution.simulator.model.SimulatedTrade;
import com.synapsesai.execution.simulator.model.SimulatedTradeStatus;

import lombok.RequiredArgsConstructor;

/**
 * Aggregates profit and loss metrics from simulated trades.
 */
@Service
@RequiredArgsConstructor
public class PnlService {

    private static final int MONETARY_SCALE = 8;
    private static final int PERCENT_SCALE = 4;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final TradeCache tradeCache;

    /**
     * Computes P&amp;L metrics from the current in-memory trade history.
     */
    public PnlSummary getSummary() {
        List<SimulatedTrade> trades = tradeCache.getAll();
        int totalTrades = trades.size();
        int executedTrades = 0;
        int rejectedTrades = 0;
        BigDecimal totalGrossProfit = BigDecimal.ZERO;
        BigDecimal totalFees = BigDecimal.ZERO;
        BigDecimal totalNetProfit = BigDecimal.ZERO;

        for (SimulatedTrade trade : trades) {
            if (trade.status() == SimulatedTradeStatus.EXECUTED) {
                executedTrades++;
                totalGrossProfit = totalGrossProfit.add(trade.sellGrossIncome().subtract(trade.buyGrossCost()));
                totalFees = totalFees.add(trade.totalFees());
                totalNetProfit = totalNetProfit.add(trade.netProfit());
            } else {
                rejectedTrades++;
            }
        }

        BigDecimal winRate = totalTrades == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(executedTrades)
                        .multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(totalTrades), PERCENT_SCALE, ROUNDING);

        return new PnlSummary(
                totalTrades,
                executedTrades,
                rejectedTrades,
                scaleMoney(totalGrossProfit),
                scaleMoney(totalFees),
                scaleMoney(totalNetProfit),
                winRate,
                Instant.now()
        );
    }

    /**
     * No-op hook used during simulation reset; metrics are derived from {@link TradeCache}.
     */
    public void reset() {
        // Metrics are computed on demand from TradeCache.
    }

    private BigDecimal scaleMoney(BigDecimal value) {
        return value.setScale(MONETARY_SCALE, ROUNDING);
    }
}
