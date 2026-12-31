export type UserRole =
  | 'ADMIN'
  | 'BUYER_STAFF'
  | 'BUYER_APPROVER'
  | 'BUYER_ADMIN'
  | 'SUPPLIER';

export type UserStatus = 'ACTIVE' | 'LOCKED';

export type OrganizationStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'SUSPENDED';

export type OrganizationType = 'PLATFORM' | 'BUYER' | 'SUPPLIER';

export type AttachmentEntityType = 'ORG_CERT' | 'RFQ_DOC' | 'QUOTATION_DOC' | 'PO_DOC';

export interface AttachmentSummary {
  id: number;
  entityType: AttachmentEntityType;
  entityId: number;
  originalFilename: string;
  contentType: string;
  sizeBytes: number;
  createdAt: string;
}

export interface UserProfile {
  userId: number;
  fullName: string;
  email: string;
  orgId: number;
  orgName: string;
  orgType: OrganizationType;
  taxCode: string;
  role: UserRole;
  userStatus: UserStatus;
  orgStatus: OrganizationStatus;
  rejectionReason: string | null;
  certificates: AttachmentSummary[];
}

export interface AuthResponse {
  accessToken: string;
  user: UserProfile;
}

export interface ApiErrorBody {
  timestamp?: string;
  status: number;
  code: string;
  message: string;
  path?: string;
  fieldErrors?: Record<string, string>;
}

export interface RegisterBuyerPayload {
  companyName: string;
  taxCode: string;
  address: string;
  contactPerson: string;
  email: string;
  phone: string;
  password: string;
}

export interface RegisterSupplierPayload extends RegisterBuyerPayload {
  categories: string;
  productsServices?: string;
  capabilities?: string;
}

export interface LoginPayload {
  email: string;
  password: string;
}

export interface ForgotPasswordPayload {
  email: string;
}

export interface ResetPasswordPayload {
  token: string;
  newPassword: string;
}

export interface MessageResponse {
  message: string;
}
