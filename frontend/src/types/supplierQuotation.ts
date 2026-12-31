import type { AttachmentSummary } from './auth';
import type { RfqInvitationStatus, RfqStatus } from './rfq';

export type QuotationStatus = 'SUBMITTED' | 'UNDER_REVIEW' | 'SELECTED' | 'NOT_SELECTED';

export const QUOTATION_STATUS_LABEL: Record<QuotationStatus, string> = {
  SUBMITTED: 'Đã gửi',
  UNDER_REVIEW: 'Đang xem xét',
  SELECTED: 'Được chọn',
  NOT_SELECTED: 'Không được chọn',
};

export const INVITATION_STATUS_LABEL: Record<RfqInvitationStatus, string> = {
  INVITED: 'Mới mời',
  VIEWED: 'Đã xem',
  QUOTED: 'Đã gửi báo giá',
  DECLINED: 'Từ chối',
};

export interface SupplierQuotation {
  id: number;
  rfqId: number;
  rfqCode: string;
  rfqTitle: string;
  buyerOrgName: string;
  unitPrice: number;
  quantity: number;
  unit: string;
  totalPrice: number;
  deliveryDays: number;
  paymentTerms: string;
  validUntil: string;
  notes: string | null;
  status: QuotationStatus;
  quotationDeadline: string | null;
  attachments: AttachmentSummary[];
  submittedAt: string;
  updatedAt: string;
}

export interface SupplierRfqSummary {
  rfqId: number;
  code: string;
  title: string;
  itemName: string;
  quantity: number;
  unit: string;
  deliveryLocation: string;
  deliveryDeadline: string | null;
  quotationDeadline: string;
  rfqStatus: RfqStatus;
  invitationStatus: RfqInvitationStatus;
  quotationStatus: QuotationStatus | null;
  myTotalPrice: number | null;
  isDemoData: boolean;
  invitedAt: string;
  viewedAt: string | null;
}

export interface SupplierRfqDetail {
  rfqId: number;
  code: string;
  title: string;
  itemName: string;
  specifications: string | null;
  quantity: number;
  unit: string;
  deliveryLocation: string;
  deliveryDeadline: string | null;
  quotationDeadline: string;
  terms: string | null;
  targetBudget?: number;
  showBudgetToSupplier: boolean;
  rfqStatus: RfqStatus;
  invitationStatus: RfqInvitationStatus;
  isDemoData: boolean;
  canSubmitQuotation: boolean;
  buyerOrgName: string;
  rfqAttachments: AttachmentSummary[];
  myQuotation: SupplierQuotation | null;
  invitedAt: string;
  viewedAt: string | null;
}

export interface SubmitQuotationPayload {
  unitPrice: number;
  quantity: number;
  deliveryDays: number;
  paymentTerms: string;
  validUntil: string;
  notes?: string;
}
