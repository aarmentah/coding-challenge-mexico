import 'package:fl_chart/fl_chart.dart';
import 'package:flutter/material.dart';

import '../models/dashboard_view_data.dart';
import '../theme/app_colors.dart';

class ExchangeVolumeChart extends StatelessWidget {
  const ExchangeVolumeChart({super.key, required this.volumes});

  final List<ExchangeVolume> volumes;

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
          Text(
            'Volume by Exchange',
            style: TextStyle(
              fontSize: 16,
              fontWeight: FontWeight.w700,
              color: AppColors.textPrimary,
            ),
          ),
          const SizedBox(height: 24),
          SizedBox(
            height: 220,
            child: BarChart(_buildChartData()),
          ),
        ],
      ),
    );
  }

  BarChartData _buildChartData() {
    final maxVolume = volumes.isEmpty
        ? 1.0
        : volumes.map((v) => v.volume).reduce((a, b) => a > b ? a : b);
    final safeMax = maxVolume <= 0 ? 1.0 : maxVolume;

    return BarChartData(
      alignment: BarChartAlignment.spaceAround,
      maxY: safeMax * 1.4,
      gridData: FlGridData(
        show: true,
        drawVerticalLine: false,
        horizontalInterval: safeMax / 4,
        getDrawingHorizontalLine: (value) => FlLine(
          color: AppColors.border,
          strokeWidth: 1,
        ),
      ),
      borderData: FlBorderData(show: false),
      titlesData: FlTitlesData(
        topTitles: const AxisTitles(sideTitles: SideTitles(showTitles: false)),
        rightTitles: const AxisTitles(sideTitles: SideTitles(showTitles: false)),
        leftTitles: AxisTitles(
          sideTitles: SideTitles(
            showTitles: true,
            reservedSize: 36,
            getTitlesWidget: (value, meta) => Text(
              value.toStringAsFixed(2),
              style: TextStyle(fontSize: 11, color: AppColors.textMuted),
            ),
          ),
        ),
        bottomTitles: AxisTitles(
          sideTitles: SideTitles(
            showTitles: true,
            reservedSize: 32,
            getTitlesWidget: (value, meta) {
              final index = value.toInt();
              if (index < 0 || index >= volumes.length) {
                return const SizedBox.shrink();
              }
              return Padding(
                padding: const EdgeInsets.only(top: 8),
                child: Text(
                  volumes[index].exchange,
                  style: TextStyle(fontSize: 11, color: AppColors.textMuted),
                ),
              );
            },
          ),
        ),
      ),
      barGroups: List.generate(volumes.length, (index) {
        final volume = volumes[index];
        return BarChartGroupData(
          x: index,
          barRods: [
            BarChartRodData(
              toY: volume.volume,
              width: 28,
              borderRadius: const BorderRadius.vertical(top: Radius.circular(6)),
              gradient: LinearGradient(
                begin: Alignment.bottomCenter,
                end: Alignment.topCenter,
                colors: [
                  AppColors.sidebar,
                  AppColors.primaryBlue,
                ],
              ),
            ),
          ],
        );
      }),
    );
  }
}
