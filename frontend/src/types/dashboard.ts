import type { PoStatus } from './po';
import type { RfqStatus } from './rfq';

export interface StatusCountPoint {
  status: string;
  label: string;
  count: number;
}

export interface MonthlySpendPoint {
  month: string;
  poCount: number;
  totalAmount: number;
}

export interface TopSupplierPoint {
  supplierOrgId: number;
  supplierName: string;
  poCount: number;
  totalSpend: number;
  isDemoData: boolean;
}

export interface RecentRfqItem {
  id: number;
  code: string;
  title: string;
  status: RfqStatus;
  isDemoData: boolean;
  createdAt: string;
}

export interface RecentPoItem {
  id: number;
  poNumber: string;
  counterpartyName: string;
  totalAmount: number;
  status: PoStatus;
  isDemoData: boolean;
  createdAt: string;
}

export interface BuyerDashboard {
  includeDemo: boolean;
  containsDemoData: boolean;
  totalRfqs: number;
  demoRfqCount: number;
  totalInvitations: number;
  totalQuotationsReceived: number;
  supplierResponseRatePercent: number;
  totalPos: number;
  demoPoCount: number;
  totalPoValue: number;
  avgProcessingHours: number | null;
  rfqsByStatus: StatusCountPoint[];
  posByStatus: StatusCountPoint[];
  monthlyPoSpend: MonthlySpendPoint[];
  topSuppliers: TopSupplierPoint[];
  recentRfqs: RecentRfqItem[];
}

export interface SupplierDashboard {
  includeDemo: boolean;
  containsDemoData: boolean;
  invitedRfqCount: number;
  openUnquotedRfqCount: number;
  totalQuotations: number;
  selectedQuotations: number;
  winRatePercent: number;
  totalPos: number;
  demoPoCount: number;
  completedPos: number;
  totalPoValue: number;
  quotationsByStatus: StatusCountPoint[];
  recentPos: RecentPoItem[];
}
