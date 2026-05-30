import 'package:flutter/material.dart';

import 'screens/dashboard_screen.dart';
import 'theme/app_theme.dart';

void main() {
  runApp(const ArbitragePlatformApp());
}

class ArbitragePlatformApp extends StatelessWidget {
  const ArbitragePlatformApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Crypto Arbitrage Dashboard',
      debugShowCheckedModeBanner: false,
      theme: AppTheme.light,
      home: DashboardScreen(useMockFallback: true),
    );
  }
}
