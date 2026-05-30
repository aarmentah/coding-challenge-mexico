import 'dart:convert';

import 'package:http/http.dart' as http;

import '../config/api_config.dart';
import '../models/approval_request.dart';
import '../models/arbitrage_opportunity.dart';
import '../models/dashboard_response.dart';
import '../models/simulated_trade.dart';

class ApiException implements Exception {
  ApiException(this.message, {this.statusCode});

  final String message;
  final int? statusCode;

  @override
  String toString() => message;
}

class ApiService {
  ApiService({
    ApiConfig? config,
    http.Client? client,
  })  : _config = config ?? ApiConfig(),
        _client = client ?? http.Client();

  final ApiConfig _config;
  final http.Client _client;

  Future<DashboardResponse> getDashboard() async {
    final json = await _getJson('${_config.simulationBaseUrl}/simulation/dashboard');
    return DashboardResponse.fromJson(json);
  }

  Future<List<SimulatedTrade>> getTrades() async {
    final list = await _getJsonList('${_config.simulationBaseUrl}/simulation/trades');
    return list
        .map((e) => SimulatedTrade.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<List<ApprovalRequest>> getPendingApprovals() async {
    final list = await _getJsonList('${_config.approvalBaseUrl}/approval/pending');
    return list
        .map((e) => ApprovalRequest.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<List<ArbitrageOpportunity>> getLatestOpportunities() async {
    final list = await _getJsonList('${_config.arbitrageBaseUrl}/arbitrage/latest');
    return list
        .map((e) => ArbitrageOpportunity.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<void> approveOpportunity(String opportunityId) async {
    await _post('${_config.approvalBaseUrl}/approval/manual/$opportunityId/approve');
  }

  Future<void> rejectOpportunity(String opportunityId) async {
    await _post('${_config.approvalBaseUrl}/approval/manual/$opportunityId/reject');
  }

  Future<void> resetSimulation() async {
    await _post('${_config.simulationBaseUrl}/simulation/reset');
  }

  Future<bool> checkHealth(String url) async {
    try {
      final response = await _client
          .get(Uri.parse(url))
          .timeout(_config.requestTimeout);
      return response.statusCode >= 200 && response.statusCode < 300;
    } catch (_) {
      return false;
    }
  }

  Future<Map<String, bool>> getSystemHealth() async {
    final checks = await Future.wait([
      _healthEntry('Binance', '${_config.binanceBaseUrl}/market-data/health'),
      _healthEntry('Kraken', '${_config.krakenBaseUrl}/market-data/health'),
      _healthEntry('Coinbase', '${_config.coinbaseBaseUrl}/market-data/health'),
      _healthEntry('Arbitrage', '${_config.arbitrageBaseUrl}/arbitrage/health'),
      _healthEntry('Simulation', '${_config.simulationBaseUrl}/simulation/health'),
      _healthEntry('Approval', '${_config.approvalBaseUrl}/approval/health'),
    ]);

    return Map.fromEntries(checks);
  }

  Future<MapEntry<String, bool>> _healthEntry(String name, String url) async {
    final online = await checkHealth(url);
    return MapEntry(name, online);
  }

  Future<Map<String, dynamic>> _getJson(String url) async {
    final response = await _client.get(Uri.parse(url)).timeout(_config.requestTimeout);
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw ApiException('GET $url failed', statusCode: response.statusCode);
    }
    return jsonDecode(response.body) as Map<String, dynamic>;
  }

  Future<List<dynamic>> _getJsonList(String url) async {
    final response = await _client.get(Uri.parse(url)).timeout(_config.requestTimeout);
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw ApiException('GET $url failed', statusCode: response.statusCode);
    }
    return jsonDecode(response.body) as List<dynamic>;
  }

  Future<void> _post(String url) async {
    final response = await _client.post(Uri.parse(url)).timeout(_config.requestTimeout);
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw ApiException('POST $url failed', statusCode: response.statusCode);
    }
  }

  void dispose() => _client.close();
}
