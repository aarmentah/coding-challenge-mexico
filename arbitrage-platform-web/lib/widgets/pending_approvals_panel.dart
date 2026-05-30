import 'package:flutter/material.dart';

import '../models/dashboard_view_data.dart';
import '../theme/app_colors.dart';

class PendingApprovalsPanel extends StatelessWidget {
  const PendingApprovalsPanel({
    super.key,
    required this.approvals,
    this.onApprove,
    this.onReject,
    this.processingOpportunityId,
  });

  final List<PendingApproval> approvals;
  final Future<void> Function(String opportunityId)? onApprove;
  final Future<void> Function(String opportunityId)? onReject;
  final String? processingOpportunityId;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.all(20),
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
            'Pending Approvals',
            style: TextStyle(
              fontSize: 16,
              fontWeight: FontWeight.w700,
              color: AppColors.textPrimary,
            ),
          ),
          const SizedBox(height: 16),
          if (approvals.isEmpty)
            Text(
              'No pending approvals',
              style: TextStyle(fontSize: 13, color: AppColors.textMuted),
            )
          else
            ...approvals.map(
              (approval) => Padding(
                padding: const EdgeInsets.only(bottom: 12),
                child: _ApprovalCard(
                  approval: approval,
                  onApprove: onApprove,
                  onReject: onReject,
                  isProcessing: processingOpportunityId == approval.opportunityId,
                ),
              ),
            ),
        ],
      ),
    );
  }
}

class _ApprovalCard extends StatelessWidget {
  const _ApprovalCard({
    required this.approval,
    this.onApprove,
    this.onReject,
    this.isProcessing = false,
  });

  final PendingApproval approval;
  final Future<void> Function(String opportunityId)? onApprove;
  final Future<void> Function(String opportunityId)? onReject;
  final bool isProcessing;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: AppColors.background,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: AppColors.border),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Expanded(
                child: Text(
                  '${approval.buyExchange} → ${approval.sellExchange}',
                  style: TextStyle(
                    fontWeight: FontWeight.w700,
                    fontSize: 13,
                    color: AppColors.textPrimary,
                  ),
                ),
              ),
              _StatusBadge(status: approval.status),
            ],
          ),
          const SizedBox(height: 10),
          _InfoRow(
            label: 'Net Profit',
            value: '\$${approval.netProfit.toStringAsFixed(2)}',
            valueColor: AppColors.success,
          ),
          const SizedBox(height: 4),
          _InfoRow(
            label: 'Volume',
            value: '${approval.volumeBtc.toStringAsFixed(2)} BTC',
          ),
          const SizedBox(height: 12),
          Row(
            children: [
              Expanded(
                child: OutlinedButton(
                  onPressed: isProcessing || onReject == null
                      ? null
                      : () => onReject!(approval.opportunityId),
                  style: OutlinedButton.styleFrom(
                    foregroundColor: AppColors.danger,
                    side: BorderSide(color: AppColors.danger.withValues(alpha: 0.5)),
                    shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(10),
                    ),
                  ),
                  child: isProcessing
                      ? const SizedBox(
                          width: 16,
                          height: 16,
                          child: CircularProgressIndicator(strokeWidth: 2),
                        )
                      : const Text('Reject'),
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: ElevatedButton(
                  onPressed: isProcessing || onApprove == null
                      ? null
                      : () => onApprove!(approval.opportunityId),
                  style: ElevatedButton.styleFrom(
                    backgroundColor: AppColors.success,
                    foregroundColor: Colors.white,
                    elevation: 0,
                    shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(10),
                    ),
                  ),
                  child: isProcessing
                      ? const SizedBox(
                          width: 16,
                          height: 16,
                          child: CircularProgressIndicator(
                            strokeWidth: 2,
                            color: Colors.white,
                          ),
                        )
                      : const Text('Approve'),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

class _StatusBadge extends StatelessWidget {
  const _StatusBadge({required this.status});

  final String status;

  @override
  Widget build(BuildContext context) {
    final isWaiting = status == 'WAITING_APPROVAL';
    final color = isWaiting ? AppColors.accent : AppColors.primaryBlue;

    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.12),
        borderRadius: BorderRadius.circular(6),
      ),
      child: Text(
        status,
        style: TextStyle(
          fontSize: 9,
          fontWeight: FontWeight.w700,
          color: color,
          letterSpacing: 0.3,
        ),
      ),
    );
  }
}

class _InfoRow extends StatelessWidget {
  const _InfoRow({
    required this.label,
    required this.value,
    this.valueColor,
  });

  final String label;
  final String value;
  final Color? valueColor;

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisAlignment: MainAxisAlignment.spaceBetween,
      children: [
        Text(
          label,
          style: TextStyle(fontSize: 12, color: AppColors.textSecondary),
        ),
        Text(
          value,
          style: TextStyle(
            fontSize: 12,
            fontWeight: FontWeight.w600,
            color: valueColor ?? AppColors.textPrimary,
          ),
        ),
      ],
    );
  }
}
