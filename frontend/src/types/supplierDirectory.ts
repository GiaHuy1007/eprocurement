import type { AttachmentSummary, OrganizationStatus } from './auth';

export interface SupplierProfile {
  id: number;
  name: string;
  taxCode: string;
  status: OrganizationStatus;
  address: string | null;
  contactPerson: string | null;
  email: string;
  phone: string | null;
  categories: string | null;
  productsServices: string | null;
  capabilities: string | null;
  certificates: AttachmentSummary[];
  averageRating: number | null;
  reviewCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface UpdateSupplierProfilePayload {
  address: string;
  contactPerson: string;
  phone: string;
  categories: string;
  productsServices?: string;
  capabilities?: string;
}

export interface BuyerSupplierSummary {
  id: number;
  name: string;
  taxCode: string;
  address: string | null;
  contactPerson: string | null;
  email: string;
  phone: string | null;
  categories: string | null;
  productsServices: string | null;
  capabilities: string | null;
  isDemoData: boolean;
  averageRating: number | null;
  reviewCount: number;
  myPoCount: number;
  certificateCount: number;
}

export interface SupplierReviewItem {
  id: number;
  rating: number;
  comment: string | null;
  reviewerLabel: string;
  ownReview: boolean;
  createdAt: string;
}

export interface BuyerSupplierDetail {
  id: number;
  name: string;
  taxCode: string;
  address: string | null;
  contactPerson: string | null;
  email: string;
  phone: string | null;
  categories: string | null;
  productsServices: string | null;
  capabilities: string | null;
  isDemoData: boolean;
  averageRating: number | null;
  reviewCount: number;
  myPoCount: number;
  certificates: AttachmentSummary[];
  reviews: SupplierReviewItem[];
  createdAt: string;
}
