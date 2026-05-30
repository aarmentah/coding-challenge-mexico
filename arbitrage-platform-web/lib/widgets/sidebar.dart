import 'package:flutter/material.dart';

import '../theme/app_colors.dart';

class Sidebar extends StatelessWidget {
  const Sidebar({super.key});

  static const _items = [
    _SidebarItem(icon: Icons.dashboard_outlined, active: true),
    _SidebarItem(icon: Icons.swap_horiz_outlined),
    _SidebarItem(icon: Icons.account_balance_wallet_outlined),
    _SidebarItem(icon: Icons.bar_chart_outlined),
    _SidebarItem(icon: Icons.notifications_outlined),
    _SidebarItem(icon: Icons.settings_outlined),
  ];

  @override
  Widget build(BuildContext context) {
    return Container(
      width: 72,
      color: AppColors.sidebar,
      child: Column(
        children: [
          const SizedBox(height: 24),
          Container(
            width: 40,
            height: 40,
            decoration: BoxDecoration(
              color: AppColors.primaryBlue,
              borderRadius: BorderRadius.circular(12),
            ),
            child: const Icon(Icons.currency_bitcoin, color: Colors.white),
          ),
          const SizedBox(height: 32),
          ..._items.map(
            (item) => Padding(
              padding: const EdgeInsets.only(bottom: 12),
              child: _SidebarButton(item: item),
            ),
          ),
          const Spacer(),
          Padding(
            padding: const EdgeInsets.only(bottom: 24),
            child: IconButton(
              onPressed: () {},
              icon: const Icon(Icons.logout, color: AppColors.textMuted),
            ),
          ),
        ],
      ),
    );
  }
}

class _SidebarItem {
  const _SidebarItem({required this.icon, this.active = false});

  final IconData icon;
  final bool active;
}

class _SidebarButton extends StatelessWidget {
  const _SidebarButton({required this.item});

  final _SidebarItem item;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: 44,
      height: 44,
      decoration: BoxDecoration(
        color: item.active ? AppColors.accent : Colors.transparent,
        borderRadius: BorderRadius.circular(12),
      ),
      child: Icon(
        item.icon,
        color: item.active ? Colors.white : AppColors.textMuted,
        size: 22,
      ),
    );
  }
}
