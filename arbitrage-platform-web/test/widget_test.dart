import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';

import 'package:arbitrage_platform_web/data/mock_dashboard_data.dart';
import 'package:arbitrage_platform_web/models/dashboard_view_data.dart';
import 'package:arbitrage_platform_web/repositories/dashboard_repository.dart';
import 'package:arbitrage_platform_web/screens/dashboard_screen.dart';
import 'package:arbitrage_platform_web/services/api_service.dart';

class _MockDashboardRepository extends DashboardRepository {
  _MockDashboardRepository()
      : super(
          apiService: ApiService(),
          useMockFallback: true,
        );

  @override
  Future<DashboardViewData> loadDashboardView() async {
    return MockDashboardData.viewData.copyWith(isOffline: false, isUsingMockData: true);
  }
}

extension on DashboardViewData {
  DashboardViewData copyWith({
    bool? isOffline,
    bool? isUsingMockData,
  }) {
    return DashboardViewData(
      netPnl: netPnl,
      netPnlFormatted: netPnlFormatted,
      executedTrades: executedTrades,
      opportunitiesToday: opportunitiesToday,
      winRate: winRate,
      winRateFormatted: winRateFormatted,
      cumulativePnl: cumulativePnl,
      pnlLabels: pnlLabels,
      hasPnlData: hasPnlData,
      exchangeVolumes: exchangeVolumes,
      pendingApprovals: pendingApprovals,
      latestTrades: latestTrades,
      wallets: wallets,
      isOffline: isOffline ?? this.isOffline,
      isUsingMockData: isUsingMockData ?? this.isUsingMockData,
      systemHealth: systemHealth,
    );
  }
}

void main() {
  testWidgets('Dashboard renders title', (WidgetTester tester) async {
    await tester.binding.setSurfaceSize(const Size(1440, 900));
    addTearDown(() => tester.binding.setSurfaceSize(null));

    await tester.pumpWidget(
      MaterialApp(
        home: DashboardScreen(
          repository: _MockDashboardRepository(),
          pollInterval: const Duration(days: 1),
        ),
      ),
    );
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    expect(find.text('Crypto Arbitrage Dashboard'), findsOneWidget);
    expect(find.text('NET P&L'), findsOneWidget);
  });
}
