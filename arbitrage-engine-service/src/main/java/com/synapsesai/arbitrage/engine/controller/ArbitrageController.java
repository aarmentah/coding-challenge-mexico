package com.synapsesai.arbitrage.engine.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.synapsesai.arbitrage.engine.dto.HealthResponse;
import com.synapsesai.arbitrage.engine.model.ArbitrageOpportunity;
import com.synapsesai.arbitrage.engine.properties.ArbitrageProperties;
import com.synapsesai.arbitrage.engine.properties.MarketTopicProperties;
import com.synapsesai.arbitrage.engine.service.ArbitrageCalculatorService;
import com.synapsesai.arbitrage.engine.service.ArbitrageOpportunityCache;
import com.synapsesai.arbitrage.engine.service.MarketTickerCache;

import lombok.RequiredArgsConstructor;

/**
 * REST endpoints exposing detected arbitrage opportunities and service health.
 */
@RestController
@RequestMapping("/arbitrage")
@RequiredArgsConstructor
public class ArbitrageController {

    private final ArbitrageOpportunityCache arbitrageOpportunityCache;
    private final MarketTickerCache marketTickerCache;
    private final ArbitrageCalculatorService arbitrageCalculatorService;
    private final MarketTopicProperties marketTopicProperties;
    private final ArbitrageProperties arbitrageProperties;

    @Value("${spring.application.name}")
    private String serviceName;

    /**
     * Returns the latest detected arbitrage opportunities stored in memory.
     */
    @GetMapping("/latest")
    public List<ArbitrageOpportunity> getLatestOpportunities() {
        return arbitrageOpportunityCache.getAll();
    }

    /**
     * Returns a lightweight health snapshot for ops and downstream services.
     */
    @GetMapping("/health")
    public HealthResponse getHealth() {
        return new HealthResponse(
                serviceName,
                marketTopicProperties.getTicker(),
                arbitrageProperties.getTopic().getOpportunity(),
                marketTickerCache.getAvailableExchanges(),
                marketTickerCache.size(),
                arbitrageOpportunityCache.size(),
                arbitrageCalculatorService.getLastTickerReceivedAt(),
                arbitrageCalculatorService.getLastOpportunityDetectedAt(),
                arbitrageProperties.getSupportedExchanges()
        );
    }
}
