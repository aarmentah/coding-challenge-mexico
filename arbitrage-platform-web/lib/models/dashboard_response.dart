import 'dashboard_summary.dart';
import 'pnl_summary.dart';
import 'simulated_trade.dart';
import 'wallet_balance.dart';

class DashboardResponse {
  DashboardResponse({
    required this.wallets,
    required this.pnl,
    required this.lastTrades,
    required this.summary,
  });

  factory DashboardResponse.fromJson(Map<String, dynamic> json) {
    return DashboardResponse(
      wallets: (json['wallets'] as List<dynamic>? ?? [])
          .map((e) => WalletBalance.fromJson(e as Map<String, dynamic>))
          .toList(),
      pnl: PnlSummary.fromJson(json['pnl'] as Map<String, dynamic>),
      lastTrades: (json['lastTrades'] as List<dynamic>? ?? [])
          .map((e) => SimulatedTrade.fromJson(e as Map<String, dynamic>))
          .toList(),
      summary: DashboardSummary.fromJson(
        json['summary'] as Map<String, dynamic>,
      ),
    );
  }

  final List<WalletBalance> wallets;
  final PnlSummary pnl;
  final List<SimulatedTrade> lastTrades;
  final DashboardSummary summary;
}
