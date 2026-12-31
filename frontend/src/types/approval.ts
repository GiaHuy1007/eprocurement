import type { AiEvaluation, BuyerQuotationComparison } from './buyerComparison';
import type { RfqStatus } from './rfq';

export type ApprovalStatus = 'PENDING' | 'APPROVED' | 'REJECTED';

export const APPROVAL_STATUS_LABEL: Record<ApprovalStatus, string> = {
  PENDING: 'Chờ phê duyệt',
  APPROVED: 'Đã phê duyệt',
  REJECTED: 'Đã từ chối',
};

export interface ApprovalRequestSummary {
  id: number;
  rfqId: number;
  rfqCode: string;
  rfqTitle: string;
  rfqStatus: RfqStatus | null;
  quotationId: number;
  supplierOrgId: number | null;
  supplierName: string;
  totalPrice: number;
  deliveryDays: number;
  paymentTerms: string;
  requestedById: number;
  requestedByName: string;
  approverId: number | null;
  approverName: string | null;
  justification: string | null;
  aiSummarySnapshot: string | null;
  decisionNote: string | null;
  status: ApprovalStatus;
  createdAt: string;
  decidedAt: string | null;
}

export interface ApprovalRequestDetail {
  approval: ApprovalRequestSummary;
  comparison: BuyerQuotationComparison;
  aiEvaluation: AiEvaluation;
  canDecide: boolean;
}
