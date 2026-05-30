import '../utils/json_utils.dart';
import 'arbitrage_opportunity.dart';

class ApprovalRequest {
  ApprovalRequest({
    required this.opportunityId,
    required this.status,
    this.opportunity,
  });

  factory ApprovalRequest.fromJson(Map<String, dynamic> json) {
    final opportunityJson = json['opportunity'] as Map<String, dynamic>?;
    return ApprovalRequest(
      opportunityId: parseJsonString(json['opportunityId']),
      status: parseJsonString(json['status']),
      opportunity: opportunityJson != null
          ? ArbitrageOpportunity.fromJson(opportunityJson)
          : null,
    );
  }

  final String opportunityId;
  final String status;
  final ArbitrageOpportunity? opportunity;
}
