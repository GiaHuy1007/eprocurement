import { apiRequest } from './client';
import type {
  SubmitQuotationPayload,
  SupplierQuotation,
  SupplierRfqDetail,
  SupplierRfqSummary,
} from '../types/supplierQuotation';

export function listInvitedRfqs(): Promise<SupplierRfqSummary[]> {
  return apiRequest<SupplierRfqSummary[]>('/api/supplier/rfqs');
}

export function getInvitedRfqDetail(rfqId: number): Promise<SupplierRfqDetail> {
  return apiRequest<SupplierRfqDetail>(`/api/supplier/rfqs/${rfqId}`);
}

export function submitSupplierQuotation(
  rfqId: number,
  payload: SubmitQuotationPayload,
): Promise<SupplierQuotation> {
  return apiRequest<SupplierQuotation>(`/api/supplier/rfqs/${rfqId}/quotation`, {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function listMyQuotations(): Promise<SupplierQuotation[]> {
  return apiRequest<SupplierQuotation[]>('/api/supplier/quotations');
}
