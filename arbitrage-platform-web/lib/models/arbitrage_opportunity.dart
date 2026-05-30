import '../utils/json_utils.dart';

class ArbitrageOpportunity {
  ArbitrageOpportunity({
    required this.id,
    required this.buyExchange,
    required this.sellExchange,
    required this.volume,
    required this.netProfit,
    required this.status,
  });

  factory ArbitrageOpportunity.fromJson(Map<String, dynamic> json) {
    return ArbitrageOpportunity(
      id: parseJsonString(json['id']),
      buyExchange: parseJsonString(json['buyExchange']),
      sellExchange: parseJsonString(json['sellExchange']),
      volume: parseJsonDouble(json['volume']),
      netProfit: parseJsonDouble(json['netProfit']),
      status: parseJsonString(json['status']),
    );
  }

  final String id;
  final String buyExchange;
  final String sellExchange;
  final double volume;
  final double netProfit;
  final String status;
}
