import 'package:flutter/material.dart';

import '../theme/app_colors.dart';

class TopBar extends StatelessWidget {
  const TopBar({
    super.key,
    this.onSearchChanged,
    this.isOffline = false,
    this.isRefreshing = false,
    this.isSystemOnline = true,
    this.onResetSimulation,
    this.isResetting = false,
  });

  final ValueChanged<String>? onSearchChanged;
  final bool isOffline;
  final bool isRefreshing;
  final bool isSystemOnline;
  final VoidCallback? onResetSimulation;
  final bool isResetting;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(24, 20, 24, 8),
      child: LayoutBuilder(
        builder: (context, constraints) {
          final compact = constraints.maxWidth < 1100;

          if (compact) {
            return Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                _BreadcrumbRow(
                  isOffline: isOffline,
                  isSystemOnline: isSystemOnline,
                  isRefreshing: isRefreshing,
                ),
                const SizedBox(height: 12),
                _ActionsRow(
                  onSearchChanged: onSearchChanged,
                  onResetSimulation: onResetSimulation,
                  isResetting: isResetting,
                ),
              ],
            );
          }

          return Row(
            children: [
              Expanded(
                child: _BreadcrumbRow(
                  isOffline: isOffline,
                  isSystemOnline: isSystemOnline,
                  isRefreshing: isRefreshing,
                ),
              ),
              _ActionsRow(
                onSearchChanged: onSearchChanged,
                onResetSimulation: onResetSimulation,
                isResetting: isResetting,
              ),
            ],
          );
        },
      ),
    );
  }
}

class _BreadcrumbRow extends StatelessWidget {
  const _BreadcrumbRow({
    required this.isOffline,
    required this.isSystemOnline,
    required this.isRefreshing,
  });

  final bool isOffline;
  final bool isSystemOnline;
  final bool isRefreshing;

  @override
  Widget build(BuildContext context) {
    return Wrap(
      crossAxisAlignment: WrapCrossAlignment.center,
      spacing: 6,
      runSpacing: 6,
      children: [
        Icon(Icons.more_horiz, size: 18, color: AppColors.textMuted),
        Text(
          'Administrator',
          style: TextStyle(
            color: AppColors.textMuted,
            fontSize: 14,
            fontWeight: FontWeight.w500,
          ),
        ),
        Text('/', style: TextStyle(color: AppColors.textMuted)),
        Text(
          'Crypto Arbitrage Dashboard',
          style: TextStyle(
            color: AppColors.accent,
            fontSize: 14,
            fontWeight: FontWeight.w600,
          ),
        ),
        _StatusBadge(
          label: isOffline ? 'Backend offline' : (isSystemOnline ? 'Online' : 'Offline'),
          color: isOffline || !isSystemOnline ? AppColors.danger : AppColors.success,
        ),
        if (isRefreshing)
          SizedBox(
            width: 14,
            height: 14,
            child: CircularProgressIndicator(
              strokeWidth: 2,
              color: AppColors.primaryBlue,
            ),
          ),
      ],
    );
  }
}

class _ActionsRow extends StatelessWidget {
  const _ActionsRow({
    this.onSearchChanged,
    this.onResetSimulation,
    this.isResetting = false,
  });

  final ValueChanged<String>? onSearchChanged;
  final VoidCallback? onResetSimulation;
  final bool isResetting;

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        if (onResetSimulation != null) ...[
          TextButton.icon(
            onPressed: isResetting ? null : onResetSimulation,
            icon: isResetting
                ? SizedBox(
                    width: 14,
                    height: 14,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  )
                : Icon(Icons.restart_alt, size: 16, color: AppColors.textSecondary),
            label: Text(
              'Reset Simulation',
              style: TextStyle(fontSize: 12, color: AppColors.textSecondary),
            ),
          ),
          const SizedBox(width: 8),
        ],
        SizedBox(
          width: 280,
          child: TextField(
            onChanged: onSearchChanged,
            decoration: InputDecoration(
              hintText: 'Search trades, exchanges...',
              hintStyle: TextStyle(color: AppColors.textMuted, fontSize: 13),
              prefixIcon: Icon(Icons.search, color: AppColors.textMuted, size: 20),
              filled: true,
              fillColor: Colors.white,
              contentPadding: const EdgeInsets.symmetric(vertical: 12),
              border: OutlineInputBorder(
                borderRadius: BorderRadius.circular(14),
                borderSide: BorderSide(color: AppColors.border),
              ),
              enabledBorder: OutlineInputBorder(
                borderRadius: BorderRadius.circular(14),
                borderSide: BorderSide(color: AppColors.border),
              ),
              focusedBorder: OutlineInputBorder(
                borderRadius: BorderRadius.circular(14),
                borderSide: BorderSide(color: AppColors.primaryBlue),
              ),
            ),
          ),
        ),
        const SizedBox(width: 16),
        IconButton(
          onPressed: () {},
          icon: const Icon(Icons.notifications_none, color: AppColors.textSecondary),
        ),
        const SizedBox(width: 8),
        _UserAvatar(),
      ],
    );
  }
}

class _StatusBadge extends StatelessWidget {
  const _StatusBadge({required this.label, required this.color});

  final String label;
  final Color color;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.12),
        borderRadius: BorderRadius.circular(6),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Container(
            width: 6,
            height: 6,
            decoration: BoxDecoration(color: color, shape: BoxShape.circle),
          ),
          const SizedBox(width: 6),
          Text(
            label,
            style: TextStyle(
              fontSize: 11,
              fontWeight: FontWeight.w600,
              color: color,
            ),
          ),
        ],
      ),
    );
  }
}

class _UserAvatar extends StatelessWidget {
  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(24),
        border: Border.all(color: AppColors.border),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          CircleAvatar(
            radius: 16,
            backgroundColor: AppColors.primaryBlue.withValues(alpha: 0.15),
            child: Text(
              'U',
              style: TextStyle(
                color: AppColors.primaryBlue,
                fontWeight: FontWeight.w700,
                fontSize: 13,
              ),
            ),
          ),
          const SizedBox(width: 8),
          Text(
            'User',
            style: TextStyle(
              fontWeight: FontWeight.w600,
              fontSize: 13,
              color: AppColors.textPrimary,
            ),
          ),
          const SizedBox(width: 4),
          Icon(Icons.keyboard_arrow_down, size: 18, color: AppColors.textMuted),
        ],
      ),
    );
  }
}
