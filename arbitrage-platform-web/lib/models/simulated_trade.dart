import '../utils/json_utils.dart';

class SimulatedTrade {
  SimulatedTrade({
    required this.id,
    required this.opportunityId,
    required this.buyExchange,
    required this.sellExchange,
    required this.volume,
    required this.netProfit,
    required this.executedAt,
    required this.status,
    required this.reason,
  });

  factory SimulatedTrade.fromJson(Map<String, dynamic> json) {
    return SimulatedTrade(
      id: parseJsonString(json['id']),
      opportunityId: parseJsonString(json['opportunityId']),
      buyExchange: parseJsonString(json['buyExchange']),
      sellExchange: parseJsonString(json['sellExchange']),
      volume: parseJsonDouble(json['volume']),
      netProfit: parseJsonDouble(json['netProfit']),
      executedAt: parseJsonString(json['executedAt']),
      status: parseJsonString(json['status']),
      reason: parseJsonString(json['reason']),
    );
  }

  final String id;
  final String opportunityId;
  final String buyExchange;
  final String sellExchange;
  final double volume;
  final double netProfit;
  final String executedAt;
  final String status;
  final String reason;

  bool get isExecuted => status.toUpperCase() == 'EXECUTED';
  bool get isRejected => status.toUpperCase() == 'REJECTED';
}
