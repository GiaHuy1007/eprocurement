export interface RfqMessage {
  id: number;
  rfqId: number;
  supplierOrgId: number;
  senderUserId: number;
  senderName: string;
  senderOrgName: string;
  senderRole: string;
  ownMessage: boolean;
  content: string;
  createdAt: string;
}

export interface BuyerMessageThreadSummary {
  supplierOrgId: number;
  supplierName: string;
  supplierTaxCode: string;
  messageCount: number;
  lastMessagePreview: string | null;
  lastMessageAt: string | null;
}
