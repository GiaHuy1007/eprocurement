import { apiRequest } from './client';
import type {
  ApprovalRequestDetail,
  ApprovalRequestSummary,
  ApprovalStatus,
} from '../types/approval';

export function listBuyerApprovals(status?: ApprovalStatus): Promise<ApprovalRequestSummary[]> {
  const qs = status ? `?status=${encodeURIComponent(status)}` : '';
  return apiRequest<ApprovalRequestSummary[]>(`/api/buyer/approvals${qs}`);
}

export function listRfqApprovals(rfqId: number): Promise<ApprovalRequestSummary[]> {
  return apiRequest<ApprovalRequestSummary[]>(`/api/buyer/rfqs/${rfqId}/approvals`);
}

export function getBuyerApprovalDetail(approvalId: number): Promise<ApprovalRequestDetail> {
  return apiRequest<ApprovalRequestDetail>(`/api/buyer/approvals/${approvalId}`);
}

export function submitRfqApprovalRequest(
  rfqId: number,
  payload: { quotationId: number; justification?: string },
): Promise<ApprovalRequestSummary> {
  return apiRequest<ApprovalRequestSummary>(`/api/buyer/rfqs/${rfqId}/approval-requests`, {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function approveApprovalRequest(
  approvalId: number,
  decisionNote?: string,
): Promise<ApprovalRequestDetail> {
  return apiRequest<ApprovalRequestDetail>(`/api/buyer/approvals/${approvalId}/approve`, {
    method: 'POST',
    body: JSON.stringify({ decisionNote: decisionNote?.trim() || undefined }),
  });
}

export function rejectApprovalRequest(
  approvalId: number,
  decisionNote: string,
): Promise<ApprovalRequestDetail> {
  return apiRequest<ApprovalRequestDetail>(`/api/buyer/approvals/${approvalId}/reject`, {
    method: 'POST',
    body: JSON.stringify({ decisionNote }),
  });
}
