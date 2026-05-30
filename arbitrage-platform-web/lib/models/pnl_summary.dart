import '../utils/json_utils.dart';

class PnlSummary {
  PnlSummary({
    required this.totalTrades,
    required this.executedTrades,
    required this.rejectedTrades,
    required this.totalNetProfit,
    required this.winRate,
  });

  factory PnlSummary.fromJson(Map<String, dynamic> json) {
    return PnlSummary(
      totalTrades: parseJsonInt(json['totalTrades']),
      executedTrades: parseJsonInt(json['executedTrades']),
      rejectedTrades: parseJsonInt(json['rejectedTrades']),
      totalNetProfit: parseJsonDouble(json['totalNetProfit']),
      winRate: parseJsonDouble(json['winRate']),
    );
  }

  final int totalTrades;
  final int executedTrades;
  final int rejectedTrades;
  final double totalNetProfit;
  final double winRate;
}
