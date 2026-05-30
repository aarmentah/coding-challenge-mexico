package com.synapsesai.execution.simulator.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.synapsesai.execution.simulator.dto.ArbitrageOpportunity;
import com.synapsesai.execution.simulator.exception.InsufficientBalanceException;
import com.synapsesai.execution.simulator.model.SimulatedTrade;
import com.synapsesai.execution.simulator.model.SimulatedTradeStatus;
import com.synapsesai.execution.simulator.model.WalletBalance;
import com.synapsesai.execution.simulator.properties.SimulationProperties;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Manages in-memory wallet balances for each exchange and asset.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WalletService {

    private static final int MONETARY_SCALE = 8;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    private static final Set<String> USD_EQUIVALENT_ASSETS = Set.of("USD", "USDT");

    private final SimulationProperties simulationProperties;

    private final Map<String, Map<String, WalletBalance>> wallets = new ConcurrentHashMap<>();

    @PostConstruct
    void initializeOnStartup() {
        initializeDefaultWallets();
    }

    /**
     * Loads wallet balances from application configuration.
     */
    public void initializeDefaultWallets() {
        simulationProperties.getWallets().forEach((exchange, assets) -> {
            String normalizedExchange = normalizeExchange(exchange);
            Map<String, WalletBalance> exchangeWallets = wallets.computeIfAbsent(
                    normalizedExchange,
                    ignored -> new ConcurrentHashMap<>());

            assets.forEach((asset, balance) -> {
                String normalizedAsset = normalizeAsset(asset);
                exchangeWallets.put(
                        normalizedAsset,
                        new WalletBalance(normalizedExchange, normalizedAsset, balance, Instant.now()));
                log.info("Initialized wallet {}:{} = {}", normalizedExchange, normalizedAsset, balance);
            });
        });
    }

    /**
     * Clears all wallets and restores defaults from configuration.
     */
    public void reset() {
        wallets.clear();
        initializeDefaultWallets();
    }

    /**
     * Returns all wallet balances sorted by exchange and asset.
     */
    public List<WalletBalance> getAllBalances() {
        List<WalletBalance> balances = new ArrayList<>();
        wallets.values().forEach(exchangeWallets -> balances.addAll(exchangeWallets.values()));
        balances.sort(Comparator.comparing(WalletBalance::exchange).thenComparing(WalletBalance::asset));
        return List.copyOf(balances);
    }

    public BigDecimal getBalance(String exchange, String asset) {
        Map<String, WalletBalance> exchangeWallets = wallets.get(normalizeExchange(exchange));
        if (exchangeWallets == null) {
            return BigDecimal.ZERO;
        }
        WalletBalance walletBalance = exchangeWallets.get(normalizeAsset(asset));
        return walletBalance != null ? walletBalance.balance() : BigDecimal.ZERO;
    }

    public String getQuoteAsset(String exchange) {
        String quoteAsset = simulationProperties.getQuoteAssets().get(normalizeExchange(exchange));
        if (quoteAsset == null) {
            throw new IllegalStateException("Quote asset not configured for exchange: " + exchange);
        }
        return normalizeAsset(quoteAsset);
    }

    /**
     * Sets an absolute wallet balance, creating the wallet when it does not exist.
     */
    public WalletBalance updateWallet(String exchange, String asset, BigDecimal balance) {
        validateExchange(exchange);
        validateAsset(asset);
        validateNonNegativeBalance(balance);

        String normalizedExchange = normalizeExchange(exchange);
        String normalizedAsset = normalizeAsset(asset);
        Instant updatedAt = Instant.now();
        WalletBalance updated = persistBalance(normalizedExchange, normalizedAsset, balance, updatedAt);

        log.info("""
                [WALLET][UPDATED]
                Exchange: {}
                Asset: {}
                Balance: {}""",
                normalizedExchange,
                normalizedAsset,
                balance);

        return updated;
    }

    /**
     * Credits funds to an existing or new wallet.
     */
    public WalletBalance deposit(String exchange, String asset, BigDecimal amount) {
        validateExchange(exchange);
        validateAsset(asset);
        validatePositiveAmount(amount);

        String normalizedExchange = normalizeExchange(exchange);
        String normalizedAsset = normalizeAsset(asset);
        Instant updatedAt = Instant.now();
        BigDecimal newBalance = getBalance(normalizedExchange, normalizedAsset).add(amount);
        WalletBalance updated = persistBalance(normalizedExchange, normalizedAsset, newBalance, updatedAt);

        log.info("""
                [WALLET][DEPOSIT]
                Exchange: {}
                Asset: {}
                Amount: {}""",
                normalizedExchange,
                normalizedAsset,
                amount);

        return updated;
    }

    /**
     * Debits funds from a wallet when sufficient balance is available.
     */
    public WalletBalance withdraw(String exchange, String asset, BigDecimal amount) {
        validateExchange(exchange);
        validateAsset(asset);
        validatePositiveAmount(amount);

        String normalizedExchange = normalizeExchange(exchange);
        String normalizedAsset = normalizeAsset(asset);
        BigDecimal currentBalance = getBalance(normalizedExchange, normalizedAsset);

        if (currentBalance.compareTo(amount) < 0) {
            throw new InsufficientBalanceException(String.format(
                    "insufficient %s balance on %s: requested=%s available=%s",
                    normalizedAsset,
                    normalizedExchange,
                    amount,
                    currentBalance));
        }

        Instant updatedAt = Instant.now();
        WalletBalance updated = persistBalance(
                normalizedExchange,
                normalizedAsset,
                currentBalance.subtract(amount),
                updatedAt);

        log.info("""
                [WALLET][WITHDRAW]
                Exchange: {}
                Asset: {}
                Amount: {}""",
                normalizedExchange,
                normalizedAsset,
                amount);

        return updated;
    }

    /**
     * Returns exchanges configured via wallets or quote-asset mappings.
     */
    public List<String> getSupportedExchanges() {
        return List.copyOf(simulationProperties.getSupportedExchanges().stream().sorted().toList());
    }

    /**
     * Returns quote assets keyed by exchange for health and dashboard consumers.
     */
    public Map<String, String> getQuoteAssetsByExchange() {
        Map<String, String> quoteAssets = new LinkedHashMap<>();
        simulationProperties.getQuoteAssets().forEach((exchange, asset) ->
                quoteAssets.put(normalizeExchange(exchange), normalizeAsset(asset)));
        return Map.copyOf(quoteAssets);
    }

    /**
     * Estimates total wallet value in USD: USD + USDT + BTC valued at the configured BTC/USD price.
     */
    public BigDecimal calculateTotalWalletValueUsd(List<WalletBalance> balances, List<SimulatedTrade> recentTrades) {
        BigDecimal quoteTotal = balances.stream()
                .filter(balance -> USD_EQUIVALENT_ASSETS.contains(balance.asset()))
                .map(WalletBalance::balance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalBtc = balances.stream()
                .filter(balance -> normalizeAsset(simulationProperties.getBaseSymbol()).equals(balance.asset()))
                .map(WalletBalance::balance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal btcPriceUsd = simulationProperties.getValuation().getBtcPriceUsd();
        if (btcPriceUsd == null || btcPriceUsd.compareTo(BigDecimal.ZERO) <= 0) {
            btcPriceUsd = estimateBtcUsdPrice(recentTrades);
        }
        return scaleMoney(quoteTotal.add(totalBtc.multiply(btcPriceUsd)));
    }

    /**
     * Validates whether the buy side has enough quote asset to cover price and fees.
     */
    public String validateBuyBalance(ArbitrageOpportunity opportunity) {
        String quoteAsset = getQuoteAsset(opportunity.buyExchange());
        BigDecimal buyGrossCost = opportunity.buyPrice().multiply(opportunity.volume());
        BigDecimal buyTotalCost = buyGrossCost.add(opportunity.buyFee());
        BigDecimal availableQuote = getBalance(opportunity.buyExchange(), quoteAsset);

        if (availableQuote.compareTo(buyTotalCost) < 0) {
            return String.format(
                    "insufficient %s balance on %s: required=%s available=%s",
                    quoteAsset,
                    opportunity.buyExchange(),
                    buyTotalCost,
                    availableQuote);
        }
        return null;
    }

    /**
     * Validates whether the sell side has enough base asset to cover the trade volume.
     */
    public String validateSellBalance(ArbitrageOpportunity opportunity) {
        String baseSymbol = normalizeAsset(simulationProperties.getBaseSymbol());
        BigDecimal availableBase = getBalance(opportunity.sellExchange(), baseSymbol);

        if (availableBase.compareTo(opportunity.volume()) < 0) {
            return String.format(
                    "insufficient %s balance on %s: required=%s available=%s",
                    baseSymbol,
                    opportunity.sellExchange(),
                    opportunity.volume(),
                    availableBase);
        }
        return null;
    }

    /**
     * Applies wallet debits and credits after a successful simulated execution.
     */
    public void applyExecution(ArbitrageOpportunity opportunity) {
        String baseSymbol = normalizeAsset(simulationProperties.getBaseSymbol());
        String buyQuoteAsset = getQuoteAsset(opportunity.buyExchange());
        String sellQuoteAsset = getQuoteAsset(opportunity.sellExchange());

        BigDecimal buyGrossCost = opportunity.buyPrice().multiply(opportunity.volume());
        BigDecimal buyTotalCost = buyGrossCost.add(opportunity.buyFee());
        BigDecimal sellGrossIncome = opportunity.sellPrice().multiply(opportunity.volume());
        BigDecimal sellNetIncome = sellGrossIncome.subtract(opportunity.sellFee());

        Instant updatedAt = Instant.now();
        debit(opportunity.buyExchange(), buyQuoteAsset, buyTotalCost, updatedAt);
        credit(opportunity.buyExchange(), baseSymbol, opportunity.volume(), updatedAt);
        debit(opportunity.sellExchange(), baseSymbol, opportunity.volume(), updatedAt);
        credit(opportunity.sellExchange(), sellQuoteAsset, sellNetIncome, updatedAt);
    }

    private void debit(String exchange, String asset, BigDecimal amount, Instant updatedAt) {
        String normalizedExchange = normalizeExchange(exchange);
        String normalizedAsset = normalizeAsset(asset);
        BigDecimal newBalance = getBalance(normalizedExchange, normalizedAsset).subtract(amount);
        validateNonNegativeBalance(newBalance);
        persistBalance(normalizedExchange, normalizedAsset, newBalance, updatedAt);
    }

    private void credit(String exchange, String asset, BigDecimal amount, Instant updatedAt) {
        String normalizedExchange = normalizeExchange(exchange);
        String normalizedAsset = normalizeAsset(asset);
        BigDecimal newBalance = getBalance(normalizedExchange, normalizedAsset).add(amount);
        persistBalance(normalizedExchange, normalizedAsset, newBalance, updatedAt);
    }

    private WalletBalance persistBalance(
            String exchange,
            String asset,
            BigDecimal balance,
            Instant updatedAt) {
        validateNonNegativeBalance(balance);
        WalletBalance walletBalance = new WalletBalance(exchange, asset, scaleMoney(balance), updatedAt);
        wallets.computeIfAbsent(exchange, ignored -> new ConcurrentHashMap<>()).put(asset, walletBalance);
        return walletBalance;
    }

    private BigDecimal estimateBtcUsdPrice(List<SimulatedTrade> recentTrades) {
        return recentTrades.stream()
                .filter(trade -> trade.status() == SimulatedTradeStatus.EXECUTED)
                .findFirst()
                .map(trade -> trade.buyPrice().add(trade.sellPrice())
                        .divide(BigDecimal.valueOf(2), MONETARY_SCALE, ROUNDING))
                .orElse(BigDecimal.ZERO);
    }

    private void validateExchange(String exchange) {
        if (exchange == null || exchange.isBlank()) {
            throw new IllegalArgumentException("Exchange must not be blank");
        }
        String normalizedExchange = normalizeExchange(exchange);
        Set<String> configuredExchanges = new LinkedHashSet<>(simulationProperties.getSupportedExchanges());

        if (!configuredExchanges.contains(normalizedExchange)) {
            throw new IllegalArgumentException("Unknown exchange: " + exchange);
        }
    }

    private void validateAsset(String asset) {
        if (asset == null || asset.isBlank()) {
            throw new IllegalArgumentException("Asset must not be blank");
        }
    }

    private void validateNonNegativeBalance(BigDecimal balance) {
        if (balance.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Balance must be greater than or equal to zero");
        }
    }

    private void validatePositiveAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
    }

    private String normalizeExchange(String exchange) {
        return exchange.trim().toUpperCase();
    }

    private String normalizeAsset(String asset) {
        return asset.trim().toUpperCase();
    }

    private BigDecimal scaleMoney(BigDecimal value) {
        return value.setScale(MONETARY_SCALE, ROUNDING);
    }
}
