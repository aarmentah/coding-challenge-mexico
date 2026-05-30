import '../utils/json_utils.dart';

class WalletBalance {
  WalletBalance({
    required this.exchange,
    required this.asset,
    required this.balance,
    this.updatedAt,
  });

  factory WalletBalance.fromJson(Map<String, dynamic> json) {
    return WalletBalance(
      exchange: parseJsonString(json['exchange']),
      asset: parseJsonString(json['asset']),
      balance: parseJsonDouble(json['balance']),
      updatedAt: json['updatedAt'] as String?,
    );
  }

  final String exchange;
  final String asset;
  final double balance;
  final String? updatedAt;
}
