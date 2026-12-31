export type PoStatus = 'ISSUED' | 'CONFIRMED' | 'DELIVERING' | 'COMPLETED' | 'CANCELLED';

export const PO_STATUS_LABEL: Record<PoStatus, string> = {
  ISSUED: 'Đã phát hành',
  CONFIRMED: 'Đã xác nhận',
  DELIVERING: 'Đang giao hàng',
  COMPLETED: 'Hoàn tất',
  CANCELLED: 'Đã hủy',
};

export const PO_STEPS: { status: PoStatus; label: string }[] = [
  { status: 'ISSUED', label: 'Đã phát hành' },
  { status: 'CONFIRMED', label: 'Đã xác nhận' },
  { status: 'DELIVERING', label: 'Đang giao hàng' },
  { status: 'COMPLETED', label: 'Hoàn tất' },
];

export interface PoReview {
  id: number;
  rating: number;
  comment: string | null;
  createdAt: string;
}

export interface PurchaseOrder {
  id: number;
  poNumber: string;
  rfqId: number;
  rfqCode: string;
  rfqTitle: string;
  itemName: string;
  quantity: number;
  unit: string;
  quotationId: number;
  buyerOrgId: number;
  buyerOrgName: string;
  supplierOrgId: number;
  supplierOrgName: string;
  supplierTaxCode: string;
  issuedById: number;
  issuedByName: string;
  totalAmount: number;
  deliveryLocation: string;
  expectedDeliveryDate: string | null;
  paymentTerms: string | null;
  status: PoStatus;
  isDemoData: boolean;
  canReview: boolean;
  review: PoReview | null;
  createdAt: string;
  updatedAt: string;
}

export interface CreatePoPayload {
  deliveryLocation?: string;
  expectedDeliveryDate?: string;
  paymentTerms?: string;
}
