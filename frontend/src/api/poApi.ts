import { apiRequest } from './client';
import type { CreatePoPayload, PoStatus, PurchaseOrder } from '../types/po';

export function issueBuyerPo(rfqId: number, payload?: CreatePoPayload): Promise<PurchaseOrder> {
  return apiRequest<PurchaseOrder>(`/api/buyer/rfqs/${rfqId}/po`, {
    method: 'POST',
    body: payload ? JSON.stringify(payload) : undefined,
  });
}

export function listBuyerPos(status?: PoStatus): Promise<PurchaseOrder[]> {
  const qs = status ? `?status=${encodeURIComponent(status)}` : '';
  return apiRequest<PurchaseOrder[]>(`/api/buyer/pos${qs}`);
}

export function getBuyerPoDetail(poId: number): Promise<PurchaseOrder> {
  return apiRequest<PurchaseOrder>(`/api/buyer/pos/${poId}`);
}

export function submitPoReview(
  poId: number,
  payload: { rating: number; comment?: string },
): Promise<PurchaseOrder> {
  return apiRequest<PurchaseOrder>(`/api/buyer/pos/${poId}/review`, {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function listSupplierPos(status?: PoStatus): Promise<PurchaseOrder[]> {
  const qs = status ? `?status=${encodeURIComponent(status)}` : '';
  return apiRequest<PurchaseOrder[]>(`/api/supplier/pos${qs}`);
}

export function getSupplierPoDetail(poId: number): Promise<PurchaseOrder> {
  return apiRequest<PurchaseOrder>(`/api/supplier/pos/${poId}`);
}

export function updateSupplierPoStatus(poId: number, status: PoStatus): Promise<PurchaseOrder> {
  return apiRequest<PurchaseOrder>(`/api/supplier/pos/${poId}/status`, {
    method: 'PATCH',
    body: JSON.stringify({ status }),
  });
}
