import '../models/dashboard_view_data.dart';

class MockDashboardData {
  static DashboardViewData get viewData => const DashboardViewData(
        netPnl: 7.63,
        netPnlFormatted: '+\$7.63',
        executedTrades: 12,
        opportunitiesToday: 34,
        winRate: 72,
        winRateFormatted: '72%',
        cumulativePnl: [0, 2.1, 1.4, 4.8, 7.63, 6.9, 9.1],
        pnlLabels: ['08:00', '09:00', '10:00', '11:00', '12:00', '13:00', '14:00'],
        hasPnlData: true,
        exchangeVolumes: [
          ExchangeVolume(exchange: 'Binance', volume: 0.12),
          ExchangeVolume(exchange: 'Kraken', volume: 0.08),
          ExchangeVolume(exchange: 'Coinbase', volume: 0.15),
        ],
        pendingApprovals: [
          PendingApproval(
            opportunityId: 'opp-001',
            buyExchange: 'COINBASE',
            sellExchange: 'BINANCE',
            netProfit: 7.63,
            volumeBtc: 0.05,
            status: 'WAITING_APPROVAL',
          ),
          PendingApproval(
            opportunityId: 'opp-002',
            buyExchange: 'KRAKEN',
            sellExchange: 'COINBASE',
            netProfit: 3.25,
            volumeBtc: 0.02,
            status: 'NOTIFIED',
          ),
        ],
        latestTrades: [
          SimulatedTradeRow(
            time: '10:32:01',
            buyExchange: 'COINBASE',
            sellExchange: 'BINANCE',
            volume: '0.05 BTC',
            netProfit: 7.63,
            status: 'EXECUTED',
            reason: 'Approved by WhatsApp',
          ),
          SimulatedTradeRow(
            time: '10:29:44',
            buyExchange: 'KRAKEN',
            sellExchange: 'BINANCE',
            volume: '0.03 BTC',
            netProfit: 0,
            status: 'REJECTED',
            reason: 'USER_REJECTED',
          ),
          SimulatedTradeRow(
            time: '10:22:10',
            buyExchange: 'BINANCE',
            sellExchange: 'COINBASE',
            volume: '0.01 BTC',
            netProfit: 1.12,
            status: 'EXECUTED',
            reason: 'Approved',
          ),
        ],
        wallets: [
          WalletBalanceGroup(
            exchange: 'BINANCE',
            btcBalance: 2,
            fiatBalance: 100000,
            fiatAsset: 'USDT',
          ),
          WalletBalanceGroup(
            exchange: 'KRAKEN',
            btcBalance: 2,
            fiatBalance: 100000,
            fiatAsset: 'USD',
          ),
          WalletBalanceGroup(
            exchange: 'COINBASE',
            btcBalance: 2,
            fiatBalance: 100000,
            fiatAsset: 'USD',
          ),
        ],
        isOffline: true,
        isUsingMockData: true,
        systemHealth: {},
      );
}
