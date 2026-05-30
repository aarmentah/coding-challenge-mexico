class ExchangeVolume {
  const ExchangeVolume({required this.exchange, required this.volume});

  final String exchange;
  final double volume;
}

class PendingApproval {
  const PendingApproval({
    required this.opportunityId,
    required this.buyExchange,
    required this.sellExchange,
    required this.netProfit,
    required this.volumeBtc,
    required this.status,
  });

  final String opportunityId;
  final String buyExchange;
  final String sellExchange;
  final double netProfit;
  final double volumeBtc;
  final String status;
}

class SimulatedTradeRow {
  const SimulatedTradeRow({
    required this.time,
    required this.buyExchange,
    required this.sellExchange,
    required this.volume,
    required this.netProfit,
    required this.status,
    required this.reason,
  });

  final String time;
  final String buyExchange;
  final String sellExchange;
  final String volume;
  final double netProfit;
  final String status;
  final String reason;

  bool get isExecuted => status.toUpperCase() == 'EXECUTED';
  bool get isRejected => status.toUpperCase() == 'REJECTED';
}

class WalletBalanceGroup {
  const WalletBalanceGroup({
    required this.exchange,
    required this.btcBalance,
    required this.fiatBalance,
    required this.fiatAsset,
  });

  final String exchange;
  final double btcBalance;
  final double fiatBalance;
  final String fiatAsset;
}

/// View model consumed by dashboard widgets.
class DashboardViewData {
  const DashboardViewData({
    required this.netPnl,
    required this.netPnlFormatted,
    required this.executedTrades,
    required this.opportunitiesToday,
    required this.winRate,
    required this.winRateFormatted,
    required this.cumulativePnl,
    required this.pnlLabels,
    required this.hasPnlData,
    required this.exchangeVolumes,
    required this.pendingApprovals,
    required this.latestTrades,
    required this.wallets,
    required this.isOffline,
    required this.isUsingMockData,
    required this.systemHealth,
  });

  final double netPnl;
  final String netPnlFormatted;
  final int executedTrades;
  final int opportunitiesToday;
  final double winRate;
  final String winRateFormatted;
  final List<double> cumulativePnl;
  final List<String> pnlLabels;
  final bool hasPnlData;
  final List<ExchangeVolume> exchangeVolumes;
  final List<PendingApproval> pendingApprovals;
  final List<SimulatedTradeRow> latestTrades;
  final List<WalletBalanceGroup> wallets;
  final bool isOffline;
  final bool isUsingMockData;
  final Map<String, bool> systemHealth;

  bool get isSystemOnline {
    if (systemHealth.isEmpty) return !isOffline;
    return systemHealth.values.any((online) => online);
  }
}
