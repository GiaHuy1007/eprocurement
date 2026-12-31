import { apiRequest } from './client';
import type { BuyerDashboard, SupplierDashboard } from '../types/dashboard';

export function getBuyerDashboard(includeDemo = true): Promise<BuyerDashboard> {
  return apiRequest<BuyerDashboard>(`/api/buyer/dashboard?includeDemo=${includeDemo}`);
}

export function getSupplierDashboard(includeDemo = true): Promise<SupplierDashboard> {
  return apiRequest<SupplierDashboard>(`/api/supplier/dashboard?includeDemo=${includeDemo}`);
}
