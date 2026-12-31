import type { AttachmentSummary } from './auth';

export type RfqStatus =
  | 'DRAFT'
  | 'OPEN'
  | 'EVALUATING'
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'PO_ISSUED'
  | 'CLOSED'
  | 'CANCELLED';

export type RfqVisibility = 'PRIVATE' | 'PUBLIC';

export type RfqInvitationStatus = 'INVITED' | 'VIEWED' | 'QUOTED' | 'DECLINED';

export const RFQ_STATUS_LABEL: Record<RfqStatus, string> = {
  DRAFT: 'Nháp (PR)',
  OPEN: 'Đang mở mời giá',
  EVALUATING: 'Đang đánh giá',
  PENDING_APPROVAL: 'Chờ phê duyệt',
  APPROVED: 'Đã phê duyệt',
  PO_ISSUED: 'Đã phát hành PO',
  CLOSED: 'Đã đóng',
  CANCELLED: 'Đã hủy',
};

export interface RfqInvitationItem {
  id: number;
  supplierOrgId: number;
  supplierName: string;
  taxCode: string;
  categories: string | null;
  status: RfqInvitationStatus;
  invitedAt: string;
  viewedAt: string | null;
}

export interface BuyerRfqSummary {
  id: number;
  code: string;
  title: string;
  itemName: string;
  quantity: number;
  unit: string;
  deliveryLocation: string;
  deliveryDeadline: string | null;
  quotationDeadline: string;
  visibility: RfqVisibility;
  status: RfqStatus;
  isDemoData: boolean;
  invitedCount: number;
  quotedCount: number;
  createdAt: string;
}

export interface BuyerRfqDetail {
  id: number;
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
  targetBudget: number | null;
  showBudgetToSupplier: boolean;
  visibility: RfqVisibility;
  status: RfqStatus;
  isDemoData: boolean;
  invitations: RfqInvitationItem[];
  attachments: AttachmentSummary[];
  quotedCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface CreateOrUpdateRfqPayload {
  title: string;
  itemName: string;
  specifications?: string;
  quantity: number;
  unit: string;
  deliveryLocation: string;
  deliveryDeadline?: string;
  quotationDeadline: string;
  terms?: string;
  targetBudget?: number | null;
  showBudgetToSupplier: boolean;
}
