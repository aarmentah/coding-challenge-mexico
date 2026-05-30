import '../utils/json_utils.dart';

class DashboardSummary {
  DashboardSummary({
    required this.activeOpportunities,
    required this.executedTrades,
    required this.rejectedTrades,
    required this.winRate,
  });

  factory DashboardSummary.fromJson(Map<String, dynamic> json) {
    return DashboardSummary(
      activeOpportunities: parseJsonInt(json['activeOpportunities']),
      executedTrades: parseJsonInt(json['executedTrades']),
      rejectedTrades: parseJsonInt(json['rejectedTrades']),
      winRate: parseJsonDouble(json['winRate']),
    );
  }

  final int activeOpportunities;
  final int executedTrades;
  final int rejectedTrades;
  final double winRate;
}
