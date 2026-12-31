import { apiRequest } from './client';
import type { BuyerMessageThreadSummary, RfqMessage } from '../types/message';

export function listBuyerRfqMessageThreads(rfqId: number): Promise<BuyerMessageThreadSummary[]> {
  return apiRequest<BuyerMessageThreadSummary[]>(`/api/buyer/rfqs/${rfqId}/message-threads`);
}

export function listBuyerRfqMessages(rfqId: number, supplierOrgId: number): Promise<RfqMessage[]> {
  return apiRequest<RfqMessage[]>(
    `/api/buyer/rfqs/${rfqId}/messages?supplierOrgId=${encodeURIComponent(String(supplierOrgId))}`,
  );
}

export function sendBuyerRfqMessage(
  rfqId: number,
  supplierOrgId: number,
  content: string,
): Promise<RfqMessage> {
  return apiRequest<RfqMessage>(`/api/buyer/rfqs/${rfqId}/messages`, {
    method: 'POST',
    body: JSON.stringify({ supplierOrgId, content }),
  });
}

export function listSupplierRfqMessages(rfqId: number): Promise<RfqMessage[]> {
  return apiRequest<RfqMessage[]>(`/api/supplier/rfqs/${rfqId}/messages`);
}

export function sendSupplierRfqMessage(rfqId: number, content: string): Promise<RfqMessage> {
  return apiRequest<RfqMessage>(`/api/supplier/rfqs/${rfqId}/messages`, {
    method: 'POST',
    body: JSON.stringify({ content }),
  });
}
