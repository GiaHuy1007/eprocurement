import { apiRequest } from './client';
import type {
  BuyerRfqDetail,
  BuyerRfqSummary,
  CreateOrUpdateRfqPayload,
  RfqStatus,
} from '../types/rfq';

export function listBuyerRfqs(filters?: {
  status?: RfqStatus;
  q?: string;
}): Promise<BuyerRfqSummary[]> {
  const params = new URLSearchParams();
  if (filters?.status) params.set('status', filters.status);
  if (filters?.q) params.set('q', filters.q);
  const qs = params.toString();
  return apiRequest<BuyerRfqSummary[]>(`/api/buyer/rfqs${qs ? `?${qs}` : ''}`);
}

export function getBuyerRfqDetail(rfqId: number): Promise<BuyerRfqDetail> {
  return apiRequest<BuyerRfqDetail>(`/api/buyer/rfqs/${rfqId}`);
}

export function createBuyerRfq(payload: CreateOrUpdateRfqPayload): Promise<BuyerRfqDetail> {
  return apiRequest<BuyerRfqDetail>('/api/buyer/rfqs', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function updateBuyerRfq(
  rfqId: number,
  payload: CreateOrUpdateRfqPayload,
): Promise<BuyerRfqDetail> {
  return apiRequest<BuyerRfqDetail>(`/api/buyer/rfqs/${rfqId}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  });
}

export function publishBuyerRfq(
  rfqId: number,
  supplierOrgIds: number[],
): Promise<BuyerRfqDetail> {
  return apiRequest<BuyerRfqDetail>(`/api/buyer/rfqs/${rfqId}/publish`, {
    method: 'POST',
    body: JSON.stringify({ supplierOrgIds }),
  });
}

export function inviteRfqSuppliers(
  rfqId: number,
  supplierOrgIds: number[],
): Promise<BuyerRfqDetail> {
  return apiRequest<BuyerRfqDetail>(`/api/buyer/rfqs/${rfqId}/invitations`, {
    method: 'POST',
    body: JSON.stringify({ supplierOrgIds }),
  });
}

export function cancelBuyerRfq(rfqId: number): Promise<BuyerRfqDetail> {
  return apiRequest<BuyerRfqDetail>(`/api/buyer/rfqs/${rfqId}/cancel`, {
    method: 'PATCH',
  });
}
