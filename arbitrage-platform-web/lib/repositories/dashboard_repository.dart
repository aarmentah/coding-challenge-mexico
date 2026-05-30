import 'package:intl/intl.dart';

import '../models/approval_request.dart';
import '../models/dashboard_response.dart';
import '../models/dashboard_view_data.dart';
import '../models/simulated_trade.dart';
import '../models/wallet_balance.dart';
import '../services/api_service.dart';

class DashboardRepository {
  DashboardRepository({
    ApiService? apiService,
    this.useMockFallback = true,
  }) : _api = apiService ?? ApiService();

  final ApiService _api;
  final bool useMockFallback;

  Future<DashboardViewData> loadDashboardView() async {
    final results = await Future.wait([
      _api.getDashboard(),
      _api.getPendingApprovals(),
      _safeGetOpportunities(),
      _api.getSystemHealth(),
    ]);

    final dashboard = results[0] as DashboardResponse;
    final pending = results[1] as List<ApprovalRequest>;
    final opportunitiesCount = results[2] as int;
    final health = results[3] as Map<String, bool>;

    var trades = dashboard.lastTrades;
    if (trades.isEmpty) {
      trades = await _safeGetTrades();
    }

    return _mapToViewData(
      dashboard: dashboard,
      trades: trades,
      pending: pending,
      opportunitiesCount: opportunitiesCount,
      health: health,
      isOffline: false,
      isUsingMockData: false,
    );
  }

  Future<void> approveOpportunity(String opportunityId) =>
      _api.approveOpportunity(opportunityId);

  Future<void> rejectOpportunity(String opportunityId) =>
      _api.rejectOpportunity(opportunityId);

  Future<void> resetSimulation() => _api.resetSimulation();

  Future<Map<String, bool>> getSystemHealth() => _api.getSystemHealth();

  Future<int> _safeGetOpportunities() async {
    try {
      final opportunities = await _api.getLatestOpportunities();
      return opportunities.length;
    } catch (_) {
      return 0;
    }
  }

  Future<List<SimulatedTrade>> _safeGetTrades() async {
    try {
      return await _api.getTrades();
    } catch (_) {
      return [];
    }
  }

  DashboardViewData _mapToViewData({
    required DashboardResponse dashboard,
    required List<SimulatedTrade> trades,
    required List<ApprovalRequest> pending,
    required int opportunitiesCount,
    required Map<String, bool> health,
    required bool isOffline,
    required bool isUsingMockData,
  }) {
    final timeFormat = DateFormat('HH:mm:ss');
    final pnl = dashboard.pnl;
    final chart = _buildCumulativePnlChart(trades);

    return DashboardViewData(
      netPnl: pnl.totalNetProfit,
      netPnlFormatted: _formatPnl(pnl.totalNetProfit),
      executedTrades: pnl.executedTrades,
      opportunitiesToday: opportunitiesCount,
      winRate: pnl.winRate,
      winRateFormatted: '${pnl.winRate.round()}%',
      cumulativePnl: chart.values,
      pnlLabels: chart.labels,
      hasPnlData: chart.hasData,
      exchangeVolumes: _buildExchangeVolumes(trades),
      pendingApprovals: pending.map(_mapPendingApproval).toList(),
      latestTrades: trades.map((t) => _mapTradeRow(t, timeFormat)).toList(),
      wallets: _groupWallets(dashboard.wallets),
      isOffline: isOffline,
      isUsingMockData: isUsingMockData,
      systemHealth: health,
    );
  }

  PendingApproval _mapPendingApproval(ApprovalRequest request) {
    final opp = request.opportunity;
    return PendingApproval(
      opportunityId: request.opportunityId,
      buyExchange: (opp?.buyExchange ?? '').toUpperCase(),
      sellExchange: (opp?.sellExchange ?? '').toUpperCase(),
      netProfit: opp?.netProfit ?? 0,
      volumeBtc: opp?.volume ?? 0,
      status: request.status,
    );
  }

  SimulatedTradeRow _mapTradeRow(SimulatedTrade trade, DateFormat timeFormat) {
    final parsed = DateTime.tryParse(trade.executedAt);
    return SimulatedTradeRow(
      time: parsed != null ? timeFormat.format(parsed) : trade.executedAt,
      buyExchange: trade.buyExchange.toUpperCase(),
      sellExchange: trade.sellExchange.toUpperCase(),
      volume: '${trade.volume.toStringAsFixed(2)} BTC',
      netProfit: trade.netProfit,
      status: trade.status.toUpperCase(),
      reason: trade.reason,
    );
  }

  String _formatPnl(double value) {
    final prefix = value >= 0 ? '+' : '-';
    return '$prefix\$${value.abs().toStringAsFixed(2)}';
  }

  _ChartSeries _buildCumulativePnlChart(List<SimulatedTrade> trades) {
    final executed = trades.where((t) => t.isExecuted).toList()
      ..sort((a, b) {
        final aDate = DateTime.tryParse(a.executedAt);
        final bDate = DateTime.tryParse(b.executedAt);
        if (aDate == null || bDate == null) {
          return a.executedAt.compareTo(b.executedAt);
        }
        return aDate.compareTo(bDate);
      });

    if (executed.isEmpty) {
      return const _ChartSeries(values: [], labels: [], hasData: false);
    }

    final format = DateFormat('HH:mm');
    var cumulative = 0.0;
    final values = <double>[];
    final labels = <String>[];

    for (final trade in executed) {
      cumulative += trade.netProfit;
      values.add(cumulative);
      final parsed = DateTime.tryParse(trade.executedAt);
      labels.add(parsed != null ? format.format(parsed) : trade.executedAt);
    }

    return _ChartSeries(values: values, labels: labels, hasData: true);
  }

  List<ExchangeVolume> _buildExchangeVolumes(List<SimulatedTrade> trades) {
    const exchanges = ['Binance', 'Kraken', 'Coinbase'];
    final volumes = {for (final e in exchanges) e: 0.0};

    for (final trade in trades) {
      _addVolume(volumes, trade.buyExchange, trade.volume);
      _addVolume(volumes, trade.sellExchange, trade.volume);
    }

    return exchanges
        .map((e) => ExchangeVolume(exchange: e, volume: volumes[e]!))
        .toList();
  }

  void _addVolume(Map<String, double> volumes, String exchange, double amount) {
    final key = _normalizeExchange(exchange);
    if (key != null) {
      volumes[key] = (volumes[key] ?? 0) + amount;
    }
  }

  String? _normalizeExchange(String exchange) {
    final normalized = exchange.toLowerCase();
    if (normalized.contains('binance')) return 'Binance';
    if (normalized.contains('kraken')) return 'Kraken';
    if (normalized.contains('coinbase')) return 'Coinbase';
    return null;
  }

  List<WalletBalanceGroup> _groupWallets(List<WalletBalance> wallets) {
    final grouped = <String, WalletBalanceGroup>{};

    for (final wallet in wallets) {
      final exchange = wallet.exchange.toUpperCase();
      final asset = wallet.asset.toUpperCase();
      final isBtc = asset == 'BTC';
      final existing = grouped[exchange];

      if (existing == null) {
        grouped[exchange] = WalletBalanceGroup(
          exchange: exchange,
          btcBalance: isBtc ? wallet.balance : 0,
          fiatBalance: isBtc ? 0 : wallet.balance,
          fiatAsset: isBtc ? 'USD' : asset,
        );
      } else {
        grouped[exchange] = WalletBalanceGroup(
          exchange: exchange,
          btcBalance: isBtc ? wallet.balance : existing.btcBalance,
          fiatBalance: isBtc ? existing.fiatBalance : wallet.balance,
          fiatAsset: isBtc ? existing.fiatAsset : asset,
        );
      }
    }

    return grouped.values.toList();
  }

  void dispose() => _api.dispose();
}

class _ChartSeries {
  const _ChartSeries({
    required this.values,
    required this.labels,
    required this.hasData,
  });

  final List<double> values;
  final List<String> labels;
  final bool hasData;
}
