import 'dart:async';

import 'package:flutter/material.dart';

import '../data/mock_dashboard_data.dart';
import '../models/dashboard_view_data.dart';
import '../repositories/dashboard_repository.dart';
import '../theme/app_colors.dart';
import '../widgets/exchange_volume_chart.dart';
import '../widgets/kpi_card.dart';
import '../widgets/latest_trades_table.dart';
import '../widgets/pending_approvals_panel.dart';
import '../widgets/pnl_chart.dart';
import '../widgets/sidebar.dart';
import '../widgets/top_bar.dart';
import '../widgets/wallet_balances_card.dart';

class DashboardScreen extends StatefulWidget {
  DashboardScreen({
    super.key,
    DashboardRepository? repository,
    this.useMockFallback = true,
    this.pollInterval = const Duration(seconds: 3),
  }) : repository = repository ?? DashboardRepository(useMockFallback: useMockFallback);

  final DashboardRepository repository;
  final bool useMockFallback;
  final Duration pollInterval;

  @override
  State<DashboardScreen> createState() => _DashboardScreenState();
}

class _DashboardScreenState extends State<DashboardScreen> {
  DashboardViewData? _data;
  bool _isInitialLoading = true;
  bool _isRefreshing = false;
  bool _isOffline = false;
  bool _isResetting = false;
  String? _processingOpportunityId;
  String _searchQuery = '';
  Timer? _pollTimer;

  @override
  void initState() {
    super.initState();
    _fetchDashboard(initial: true);
    _pollTimer = Timer.periodic(widget.pollInterval, (_) {
      _fetchDashboard(silent: true);
    });
  }

  @override
  void dispose() {
    _pollTimer?.cancel();
    widget.repository.dispose();
    super.dispose();
  }

  Future<void> _fetchDashboard({bool initial = false, bool silent = false}) async {
    if (initial) {
      setState(() => _isInitialLoading = true);
    } else if (silent) {
      setState(() => _isRefreshing = true);
    }

    try {
      final data = await widget.repository.loadDashboardView();
      if (!mounted) return;
      setState(() {
        _data = data;
        _isOffline = false;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        if (_data == null && widget.useMockFallback) {
          _data = MockDashboardData.viewData;
        }
        _isOffline = true;
      });
    }

    if (!mounted) return;
    setState(() {
      _isInitialLoading = false;
      _isRefreshing = false;
    });
  }

  Future<void> _handleApprove(String opportunityId) async {
    setState(() => _processingOpportunityId = opportunityId);
    try {
      await widget.repository.approveOpportunity(opportunityId);
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Opportunity approved')),
      );
      await _fetchDashboard(silent: true);
    } catch (_) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: const Text('Failed to approve opportunity'),
          backgroundColor: AppColors.danger,
        ),
      );
    } finally {
      if (mounted) setState(() => _processingOpportunityId = null);
    }
  }

  Future<void> _handleReject(String opportunityId) async {
    setState(() => _processingOpportunityId = opportunityId);
    try {
      await widget.repository.rejectOpportunity(opportunityId);
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Opportunity rejected')),
      );
      await _fetchDashboard(silent: true);
    } catch (_) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: const Text('Failed to reject opportunity'),
          backgroundColor: AppColors.danger,
        ),
      );
    } finally {
      if (mounted) setState(() => _processingOpportunityId = null);
    }
  }

  Future<void> _handleResetSimulation() async {
    setState(() => _isResetting = true);
    try {
      await widget.repository.resetSimulation();
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Simulation reset')),
      );
      await _fetchDashboard(silent: true);
    } catch (_) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: const Text('Failed to reset simulation'),
          backgroundColor: AppColors.danger,
        ),
      );
    } finally {
      if (mounted) setState(() => _isResetting = false);
    }
  }

  List<SimulatedTradeRow> _filterTrades(List<SimulatedTradeRow> trades) {
    if (_searchQuery.isEmpty) return trades;
    final query = _searchQuery.toLowerCase();
    return trades.where((trade) {
      return trade.buyExchange.toLowerCase().contains(query) ||
          trade.sellExchange.toLowerCase().contains(query) ||
          trade.status.toLowerCase().contains(query) ||
          trade.reason.toLowerCase().contains(query);
    }).toList();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: Row(
        children: [
          const Sidebar(),
          Expanded(
            child: Column(
              children: [
                TopBar(
                  onSearchChanged: (value) {
                    setState(() => _searchQuery = value.trim());
                  },
                  isOffline: _isOffline,
                  isRefreshing: _isRefreshing,
                  isSystemOnline: _data?.isSystemOnline ?? false,
                  onResetSimulation: _handleResetSimulation,
                  isResetting: _isResetting,
                ),
                Expanded(
                  child: _isInitialLoading && _data == null
                      ? const Center(child: CircularProgressIndicator())
                      : _buildContent(),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildContent() {
    final data = _data ?? MockDashboardData.viewData;
    final filteredTrades = _filterTrades(data.latestTrades);

    return RefreshIndicator(
      onRefresh: () => _fetchDashboard(silent: true),
      child: SingleChildScrollView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.fromLTRB(24, 8, 24, 24),
        child: Column(
          children: [
            _KpiRow(data: data),
            const SizedBox(height: 20),
            LayoutBuilder(
              builder: (context, constraints) {
                final isWide = constraints.maxWidth >= 1200;

                if (isWide) {
                  return Row(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Expanded(
                        flex: 5,
                        child: Column(
                          children: [
                            Row(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Expanded(
                                  child: PnlChart(
                                    data: data.cumulativePnl,
                                    labels: data.pnlLabels,
                                    hasData: data.hasPnlData,
                                  ),
                                ),
                                const SizedBox(width: 16),
                                Expanded(
                                  child: ExchangeVolumeChart(
                                    volumes: data.exchangeVolumes,
                                  ),
                                ),
                              ],
                            ),
                            const SizedBox(height: 16),
                            LatestTradesTable(trades: filteredTrades),
                          ],
                        ),
                      ),
                      const SizedBox(width: 16),
                      SizedBox(
                        width: 320,
                        child: Column(
                          children: [
                            PendingApprovalsPanel(
                              approvals: data.pendingApprovals,
                              onApprove: _handleApprove,
                              onReject: _handleReject,
                              processingOpportunityId: _processingOpportunityId,
                            ),
                            const SizedBox(height: 16),
                            WalletBalancesCard(wallets: data.wallets),
                          ],
                        ),
                      ),
                    ],
                  );
                }

                return Column(
                  children: [
                    PnlChart(
                      data: data.cumulativePnl,
                      labels: data.pnlLabels,
                      hasData: data.hasPnlData,
                    ),
                    const SizedBox(height: 16),
                    ExchangeVolumeChart(volumes: data.exchangeVolumes),
                    const SizedBox(height: 16),
                    PendingApprovalsPanel(
                      approvals: data.pendingApprovals,
                      onApprove: _handleApprove,
                      onReject: _handleReject,
                      processingOpportunityId: _processingOpportunityId,
                    ),
                    const SizedBox(height: 16),
                    WalletBalancesCard(wallets: data.wallets),
                    const SizedBox(height: 16),
                    LatestTradesTable(trades: filteredTrades),
                  ],
                );
              },
            ),
          ],
        ),
      ),
    );
  }
}

class _KpiRow extends StatelessWidget {
  const _KpiRow({required this.data});

  final DashboardViewData data;

  @override
  Widget build(BuildContext context) {
    final pnlColor = data.netPnl >= 0 ? AppColors.success : AppColors.danger;
    final pnlIcon = data.netPnl >= 0 ? Icons.trending_up : Icons.trending_down;

    return LayoutBuilder(
      builder: (context, constraints) {
        final isCompact = constraints.maxWidth < 900;
        final children = [
          KpiCard(
            title: 'Net P&L',
            value: data.netPnlFormatted,
            icon: pnlIcon,
            iconColor: pnlColor,
            valueColor: pnlColor,
          ),
          KpiCard(
            title: 'Executed Trades',
            value: '${data.executedTrades}',
            subtitle: 'Approved executions',
            icon: Icons.check_circle_outline,
            iconColor: AppColors.primaryBlue,
          ),
          KpiCard(
            title: 'Opportunities',
            value: '${data.opportunitiesToday}',
            subtitle: 'Detected today',
            icon: Icons.flash_on_outlined,
            iconColor: AppColors.accent,
          ),
          KpiCard(
            title: 'Win Rate',
            value: data.winRateFormatted,
            subtitle: 'Executed vs rejected',
            icon: Icons.pie_chart_outline,
            iconColor: AppColors.sidebar,
          ),
        ];

        if (isCompact) {
          return Column(
            children: [
              for (var i = 0; i < children.length; i++) ...[
                if (i > 0) const SizedBox(height: 12),
                children[i],
              ],
            ],
          );
        }

        return Row(
          children: [
            for (var i = 0; i < children.length; i++) ...[
              if (i > 0) const SizedBox(width: 16),
              Expanded(child: children[i]),
            ],
          ],
        );
      },
    );
  }
}
