import { apiRequest } from './client';
import type { AiEvaluation, BuyerQuotationComparison } from '../types/buyerComparison';

export function getBuyerRfqQuotations(rfqId: number): Promise<BuyerQuotationComparison> {
  return apiRequest<BuyerQuotationComparison>(`/api/buyer/rfqs/${rfqId}/quotations`);
}

export function evaluateBuyerRfqAi(rfqId: number): Promise<AiEvaluation> {
  return apiRequest<AiEvaluation>(`/api/buyer/rfqs/${rfqId}/ai-evaluate`, {
    method: 'POST',
  });
}
