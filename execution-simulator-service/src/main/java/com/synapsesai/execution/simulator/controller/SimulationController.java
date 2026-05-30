package com.synapsesai.execution.simulator.controller;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.synapsesai.execution.simulator.dto.BulkWalletUpdateResponse;
import com.synapsesai.execution.simulator.dto.DashboardResponse;
import com.synapsesai.execution.simulator.dto.DemoOpportunityRequest;
import com.synapsesai.execution.simulator.dto.PnlSummary;
import com.synapsesai.execution.simulator.dto.ResetResponse;
import com.synapsesai.execution.simulator.dto.SimulationHealthResponse;
import com.synapsesai.execution.simulator.dto.WalletDepositRequest;
import com.synapsesai.execution.simulator.dto.WalletUpdateRequest;
import com.synapsesai.execution.simulator.dto.WalletWithdrawRequest;
import com.synapsesai.execution.simulator.model.SimulatedTrade;
import com.synapsesai.execution.simulator.model.WalletBalance;
import com.synapsesai.execution.simulator.properties.ArbitrageTopicProperties;
import com.synapsesai.execution.simulator.properties.SimulationProperties;
import com.synapsesai.execution.simulator.properties.TradeTopicProperties;
import com.synapsesai.execution.simulator.service.DemoOpportunityService;
import com.synapsesai.execution.simulator.service.PnlService;
import com.synapsesai.execution.simulator.service.SimulationAdminService;
import com.synapsesai.execution.simulator.service.SimulationService;
import com.synapsesai.execution.simulator.service.TradeCache;
import com.synapsesai.execution.simulator.service.WalletService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * REST endpoints exposing simulated trades, wallets, P&amp;L, and admin operations for the UI.
 */
@RestController
@RequestMapping("/simulation")
@RequiredArgsConstructor
public class SimulationController {

    private final TradeCache tradeCache;
    private final WalletService walletService;
    private final PnlService pnlService;
    private final SimulationService simulationService;
    private final SimulationAdminService simulationAdminService;
    private final DemoOpportunityService demoOpportunityService;
    private final ArbitrageTopicProperties arbitrageTopicProperties;
    private final TradeTopicProperties tradeTopicProperties;
    private final SimulationProperties simulationProperties;

    @Value("${spring.application.name}")
    private String serviceName;

    @GetMapping("/trades")
    public List<SimulatedTrade> getAllTrades() {
        return tradeCache.getAll();
    }

    @GetMapping("/trades/executed")
    public List<SimulatedTrade> getExecutedTrades() {
        return tradeCache.getExecuted();
    }

    @GetMapping("/trades/rejected")
    public List<SimulatedTrade> getRejectedTrades() {
        return tradeCache.getRejected();
    }

    @GetMapping("/wallets")
    public List<WalletBalance> getWallets() {
        return walletService.getAllBalances();
    }

    @GetMapping("/pnl")
    public PnlSummary getPnl() {
        return pnlService.getSummary();
    }

    @GetMapping("/dashboard")
    public DashboardResponse getDashboard() {
        return simulationAdminService.buildDashboard();
    }

    @PostMapping("/reset")
    public ResetResponse resetSimulation() {
        return simulationAdminService.resetSimulation();
    }

    @PostMapping("/wallets")
    public WalletBalance updateWallet(@Valid @RequestBody WalletUpdateRequest request) {
        return walletService.updateWallet(request.exchange(), request.asset(), request.balance());
    }

    @PostMapping("/wallets/bulk")
    public BulkWalletUpdateResponse updateWalletsBulk(@Valid @RequestBody List<@Valid WalletUpdateRequest> requests) {
        List<WalletBalance> updatedWallets = new ArrayList<>(requests.size());
        for (WalletUpdateRequest request : requests) {
            updatedWallets.add(walletService.updateWallet(
                    request.exchange(),
                    request.asset(),
                    request.balance()));
        }
        return new BulkWalletUpdateResponse(updatedWallets);
    }

    @PostMapping("/wallets/deposit")
    public WalletBalance deposit(@Valid @RequestBody WalletDepositRequest request) {
        return walletService.deposit(request.exchange(), request.asset(), request.amount());
    }

    @PostMapping("/wallets/withdraw")
    public WalletBalance withdraw(@Valid @RequestBody WalletWithdrawRequest request) {
        return walletService.withdraw(request.exchange(), request.asset(), request.amount());
    }

    @PostMapping("/test/opportunity")
    public SimulatedTrade injectDemoOpportunity(@Valid @RequestBody DemoOpportunityRequest request) {
        return demoOpportunityService.injectOpportunity(request);
    }

    @GetMapping("/health")
    public SimulationHealthResponse getHealth() {
        return new SimulationHealthResponse(
                serviceName,
                simulationProperties.isApprovalRequired(),
                arbitrageTopicProperties.getTopic().getOpportunity(),
                tradeTopicProperties.getTopic().getApproved(),
                tradeTopicProperties.getTopic().getRejected(),
                tradeTopicProperties.getTopic().getSimulated(),
                walletService.getSupportedExchanges(),
                walletService.getQuoteAssetsByExchange(),
                simulationService.getConsumedApprovedTrades(),
                simulationService.getConsumedRejectedTrades(),
                simulationService.getExecutedTrades(),
                simulationService.getRejectedTrades(),
                simulationService.getLastOpportunityReceivedAt(),
                simulationService.getLastTradeSimulatedAt());
    }
}
