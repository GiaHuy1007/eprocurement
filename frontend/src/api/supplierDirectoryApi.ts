import { apiRequest } from './client';
import type {
  BuyerSupplierDetail,
  BuyerSupplierSummary,
  SupplierProfile,
  UpdateSupplierProfilePayload,
} from '../types/supplierDirectory';

export function getOwnSupplierProfile(): Promise<SupplierProfile> {
  return apiRequest<SupplierProfile>('/api/supplier/profile');
}

export function updateOwnSupplierProfile(
  payload: UpdateSupplierProfilePayload,
): Promise<SupplierProfile> {
  return apiRequest<SupplierProfile>('/api/supplier/profile', {
    method: 'PUT',
    body: JSON.stringify(payload),
  });
}

export function listBuyerSuppliers(filters?: {
  category?: string;
  q?: string;
}): Promise<BuyerSupplierSummary[]> {
  const params = new URLSearchParams();
  if (filters?.category) {
    params.set('category', filters.category);
  }
  if (filters?.q) {
    params.set('q', filters.q);
  }
  const qs = params.toString();
  return apiRequest<BuyerSupplierSummary[]>(`/api/buyer/suppliers${qs ? `?${qs}` : ''}`);
}

export function listSupplierCategories(): Promise<string[]> {
  return apiRequest<string[]>('/api/buyer/suppliers/categories');
}

export function getBuyerSupplierDetail(supplierOrgId: number): Promise<BuyerSupplierDetail> {
  return apiRequest<BuyerSupplierDetail>(`/api/buyer/suppliers/${supplierOrgId}`);
}
