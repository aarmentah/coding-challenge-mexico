package com.synapsesai.execution.simulator.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.synapsesai.execution.simulator.dto.ArbitrageOpportunity;
import com.synapsesai.execution.simulator.model.ArbitrageOpportunityStatus;
import com.synapsesai.execution.simulator.model.SimulatedTrade;
import com.synapsesai.execution.simulator.model.SimulatedTradeStatus;
import com.synapsesai.execution.simulator.publisher.SimulatedTradePublisher;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Simulates arbitrage execution against in-memory wallets.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SimulationService {

    private static final int MONETARY_SCALE = 8;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    private final WalletService walletService;
    private final TradeCache tradeCache;
    private final SimulatedTradePublisher simulatedTradePublisher;

    private volatile long consumedOpportunities;
    private volatile long consumedApprovedTrades;
    private volatile long consumedRejectedTrades;
    private volatile long executedTrades;
    private volatile long rejectedTrades;
    private volatile Instant lastOpportunityReceivedAt;
    private volatile Instant lastTradeSimulatedAt;

    /**
     * Validates and simulates execution for a direct arbitrage opportunity (legacy auto mode).
     *
     * @return the simulated trade, either EXECUTED or REJECTED
     */
    public SimulatedTrade processOpportunity(ArbitrageOpportunity opportunity) {
        consumedOpportunities++;
        lastOpportunityReceivedAt = Instant.now();

        log.info("""
                [OPPORTUNITY][RECEIVED]
                Buy: {} {} @ {}
                Sell: {} {} @ {}
                Volume: {}
                Net Profit: {}""",
                opportunity.buyExchange(),
                opportunity.buySymbol(),
                opportunity.buyPrice(),
                opportunity.sellExchange(),
                opportunity.sellSymbol(),
                opportunity.sellPrice(),
                opportunity.volume(),
                opportunity.netProfit());

        return executeSimulation(opportunity, false);
    }

    /**
     * Simulates execution for a WhatsApp-approved opportunity.
     */
    public SimulatedTrade simulateApprovedOpportunity(ArbitrageOpportunity opportunity) {
        consumedApprovedTrades++;
        lastOpportunityReceivedAt = Instant.now();

        log.info("""
                [TRADE][APPROVED_RECEIVED]
                Opportunity: {}""",
                opportunity.id());

        return executeSimulation(opportunity, true);
    }

    /**
     * Records a rejected opportunity without modifying wallets or P&amp;L profit metrics.
     */
    public SimulatedTrade recordRejectedOpportunity(ArbitrageOpportunity opportunity, String reason) {
        consumedRejectedTrades++;
        lastOpportunityReceivedAt = Instant.now();

        String rejectionReason = reason != null && !reason.isBlank() ? reason : "UNKNOWN";

        log.info("""
                [TRADE][REJECTED_RECEIVED]
                Opportunity: {}
                Reason: {}""",
                opportunity.id(),
                rejectionReason);

        SimulatedTrade trade = buildExternalRejectedTrade(opportunity, rejectionReason);
        rejectedTrades++;
        tradeCache.add(trade);
        lastTradeSimulatedAt = trade.executedAt();
        simulatedTradePublisher.publish(trade).subscribe();
        return trade;
    }

    public long getConsumedOpportunities() {
        return consumedOpportunities;
    }

    public long getConsumedApprovedTrades() {
        return consumedApprovedTrades;
    }

    public long getConsumedRejectedTrades() {
        return consumedRejectedTrades;
    }

    public long getExecutedTrades() {
        return executedTrades;
    }

    public long getRejectedTrades() {
        return rejectedTrades;
    }

    public Instant getLastOpportunityReceivedAt() {
        return lastOpportunityReceivedAt;
    }

    public Instant getLastTradeSimulatedAt() {
        return lastTradeSimulatedAt;
    }

    /**
     * Resets internal counters used by health and dashboard summaries.
     */
    public void resetMetrics() {
        consumedOpportunities = 0;
        consumedApprovedTrades = 0;
        consumedRejectedTrades = 0;
        executedTrades = 0;
        rejectedTrades = 0;
        lastOpportunityReceivedAt = null;
        lastTradeSimulatedAt = null;
    }

    private SimulatedTrade executeSimulation(ArbitrageOpportunity opportunity, boolean fromApproval) {
        String rejectionReason = validateOpportunity(opportunity, fromApproval);
        SimulatedTrade trade = buildTrade(opportunity, rejectionReason);

        if (trade.status() == SimulatedTradeStatus.EXECUTED) {
            walletService.applyExecution(opportunity);
            executedTrades++;
            log.info("""
                    [TRADE][EXECUTED]
                    Opportunity: {}
                    Buy Exchange: {}
                    Sell Exchange: {}
                    Net Profit: {}""",
                    opportunity.id(),
                    opportunity.buyExchange(),
                    opportunity.sellExchange(),
                    trade.netProfit());
        } else {
            rejectedTrades++;
            log.info("""
                    [TRADE][REJECTED]
                    Opportunity: {}
                    Reason: {}""",
                    opportunity.id(),
                    trade.reason());
        }

        tradeCache.add(trade);
        lastTradeSimulatedAt = trade.executedAt();
        simulatedTradePublisher.publish(trade).subscribe();
        return trade;
    }

    private String validateOpportunity(ArbitrageOpportunity opportunity, boolean fromApproval) {
        if (!isAllowedStatus(opportunity.status(), fromApproval)) {
            return "opportunity status is not allowed: " + opportunity.status();
        }

        if (opportunity.netProfit() == null || opportunity.netProfit().compareTo(BigDecimal.ZERO) <= 0) {
            return "net profit must be greater than zero";
        }

        String buyValidation = walletService.validateBuyBalance(opportunity);
        if (buyValidation != null) {
            return buyValidation;
        }

        return walletService.validateSellBalance(opportunity);
    }

    private boolean isAllowedStatus(ArbitrageOpportunityStatus status, boolean fromApproval) {
        if (fromApproval) {
            return status == ArbitrageOpportunityStatus.DETECTED
                    || status == ArbitrageOpportunityStatus.APPROVED;
        }
        return status == ArbitrageOpportunityStatus.DETECTED;
    }

    private SimulatedTrade buildTrade(ArbitrageOpportunity opportunity, String rejectionReason) {
        String buyQuoteAsset = walletService.getQuoteAsset(opportunity.buyExchange());
        String sellQuoteAsset = walletService.getQuoteAsset(opportunity.sellExchange());
        BigDecimal buyGrossCost = scaleMoney(opportunity.buyPrice().multiply(opportunity.volume()));
        BigDecimal sellGrossIncome = scaleMoney(opportunity.sellPrice().multiply(opportunity.volume()));
        Instant executedAt = Instant.now();

        if (rejectionReason != null) {
            return new SimulatedTrade(
                    UUID.randomUUID(),
                    opportunity.id(),
                    opportunity.buyExchange(),
                    opportunity.sellExchange(),
                    opportunity.baseSymbol(),
                    buyQuoteAsset,
                    sellQuoteAsset,
                    opportunity.volume(),
                    opportunity.buyPrice(),
                    opportunity.sellPrice(),
                    buyGrossCost,
                    sellGrossIncome,
                    opportunity.buyFee(),
                    opportunity.sellFee(),
                    opportunity.totalFees(),
                    opportunity.netProfit(),
                    opportunity.netProfitPercent(),
                    executedAt,
                    SimulatedTradeStatus.REJECTED,
                    rejectionReason);
        }

        return new SimulatedTrade(
                UUID.randomUUID(),
                opportunity.id(),
                opportunity.buyExchange(),
                opportunity.sellExchange(),
                opportunity.baseSymbol(),
                buyQuoteAsset,
                sellQuoteAsset,
                opportunity.volume(),
                opportunity.buyPrice(),
                opportunity.sellPrice(),
                buyGrossCost,
                sellGrossIncome,
                opportunity.buyFee(),
                opportunity.sellFee(),
                opportunity.totalFees(),
                opportunity.netProfit(),
                opportunity.netProfitPercent(),
                executedAt,
                SimulatedTradeStatus.EXECUTED,
                null);
    }

    private SimulatedTrade buildExternalRejectedTrade(ArbitrageOpportunity opportunity, String reason) {
        String buyQuoteAsset = walletService.getQuoteAsset(opportunity.buyExchange());
        String sellQuoteAsset = walletService.getQuoteAsset(opportunity.sellExchange());
        BigDecimal buyGrossCost = scaleMoney(opportunity.buyPrice().multiply(opportunity.volume()));
        BigDecimal sellGrossIncome = scaleMoney(opportunity.sellPrice().multiply(opportunity.volume()));

        return new SimulatedTrade(
                UUID.randomUUID(),
                opportunity.id(),
                opportunity.buyExchange(),
                opportunity.sellExchange(),
                opportunity.baseSymbol(),
                buyQuoteAsset,
                sellQuoteAsset,
                opportunity.volume(),
                opportunity.buyPrice(),
                opportunity.sellPrice(),
                buyGrossCost,
                sellGrossIncome,
                opportunity.buyFee(),
                opportunity.sellFee(),
                opportunity.totalFees(),
                opportunity.netProfit(),
                opportunity.netProfitPercent(),
                Instant.now(),
                SimulatedTradeStatus.REJECTED,
                reason);
    }

    private BigDecimal scaleMoney(BigDecimal value) {
        return value.setScale(MONETARY_SCALE, ROUNDING);
    }
}
