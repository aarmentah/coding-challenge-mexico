import 'package:flutter/material.dart';

import '../models/dashboard_view_data.dart';
import '../theme/app_colors.dart';

class LatestTradesTable extends StatelessWidget {
  const LatestTradesTable({super.key, required this.trades});

  final List<SimulatedTradeRow> trades;

  static const _columns = [
    'Time',
    'Buy',
    'Sell',
    'Volume',
    'Net Profit',
    'Status',
    'Reason',
  ];

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.all(24),
      decoration: BoxDecoration(
        color: AppColors.card,
        borderRadius: BorderRadius.circular(20),
        boxShadow: [
          BoxShadow(
            color: Colors.black.withValues(alpha: 0.04),
            blurRadius: 16,
            offset: const Offset(0, 4),
          ),
        ],
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(
                'Latest Simulated Trades',
                style: TextStyle(
                  fontSize: 16,
                  fontWeight: FontWeight.w700,
                  color: AppColors.textPrimary,
                ),
              ),
              TextButton(
                onPressed: () {},
                child: Text(
                  'view all trades',
                  style: TextStyle(
                    color: AppColors.accent,
                    fontWeight: FontWeight.w600,
                    fontSize: 13,
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: 8),
          if (trades.isEmpty)
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 24),
              child: Center(
                child: Text(
                  'No trades yet',
                  style: TextStyle(color: AppColors.textMuted, fontSize: 14),
                ),
              ),
            )
          else
            SingleChildScrollView(
              scrollDirection: Axis.horizontal,
              child: DataTable(
                headingRowColor: WidgetStateProperty.all(Colors.transparent),
                dataRowMinHeight: 48,
                dataRowMaxHeight: 56,
                columnSpacing: 32,
                horizontalMargin: 0,
                columns: _columns
                    .map(
                      (col) => DataColumn(
                        label: Text(
                          col.toUpperCase(),
                          style: TextStyle(
                            fontSize: 11,
                            fontWeight: FontWeight.w600,
                            color: AppColors.textMuted,
                            letterSpacing: 0.5,
                          ),
                        ),
                      ),
                    )
                    .toList(),
                rows: trades.map(_buildRow).toList(),
              ),
            ),
        ],
      ),
    );
  }

  DataRow _buildRow(SimulatedTradeRow trade) {
    final profitText = trade.netProfit >= 0
        ? '+\$${trade.netProfit.toStringAsFixed(2)}'
        : '-\$${trade.netProfit.abs().toStringAsFixed(2)}';

    return DataRow(
      cells: [
        _cell(trade.time, bold: true),
        _cell(trade.buyExchange),
        _cell(trade.sellExchange),
        _cell(trade.volume),
        _cell(
          profitText,
          color: trade.isExecuted
              ? AppColors.success
              : trade.isRejected
                  ? AppColors.textMuted
                  : AppColors.textPrimary,
        ),
        _cell(
          trade.status,
          color: trade.isExecuted
              ? AppColors.success
              : trade.isRejected
                  ? AppColors.danger
                  : AppColors.textPrimary,
        ),
        _cell(trade.reason, color: AppColors.textSecondary),
      ],
    );
  }

  DataCell _cell(String text, {bool bold = false, Color? color}) {
    return DataCell(
      Text(
        text,
        style: TextStyle(
          fontSize: 13,
          fontWeight: bold ? FontWeight.w600 : FontWeight.w400,
          color: color ?? AppColors.textPrimary,
        ),
      ),
    );
  }
}
