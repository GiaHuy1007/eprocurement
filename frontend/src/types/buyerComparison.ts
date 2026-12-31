import type { AttachmentSummary } from './auth';
import type { RfqStatus } from './rfq';
import type { QuotationStatus } from './supplierQuotation';

export interface BuyerQuotationItem {
  id: number;
  supplierOrgId: number;
  supplierName: string;
  supplierTaxCode: string;
  unitPrice: number;
  quantity: number;
  totalPrice: number;
  deliveryDays: number;
  paymentTerms: string;
  validUntil: string;
  notes: string | null;
  status: QuotationStatus;
  averageRating: number | null;
  reviewCount: number;
  withinBudget: boolean | null;
  attachments: AttachmentSummary[];
  submittedAt: string;
  updatedAt: string;
}

export interface BuyerQuotationComparison {
  rfqId: number;
  rfqCode: string;
  rfqTitle: string;
  quantity: number;
  unit: string;
  targetBudget: number | null;
  rfqStatus: RfqStatus;
  quotations: BuyerQuotationItem[];
}

export interface AiCriteriaWeights {
  price: number;
  delivery: number;
  payment: number;
  reputation: number;
}

export interface AiQuotationScore {
  quotationId: number;
  supplierOrgId: number;
  supplierName: string;
  rank: number;
  totalScore: number;
  priceScore: number;
  deliveryScore: number;
  paymentScore: number;
  reputationScore: number;
  recommended: boolean;
  badgeText: string;
  pros: string[];
  cons: string[];
}

export interface AiEvaluation {
  rfqId: number;
  simulated: boolean;
  disclaimer: string;
  methodology: string;
  weights: AiCriteriaWeights;
  recommendedQuotationId: number | null;
  recommendedSupplierName: string | null;
  summary: string;
  scores: AiQuotationScore[];
}
