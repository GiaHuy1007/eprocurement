import type {
  AttachmentSummary,
  OrganizationStatus,
  OrganizationType,
  UserRole,
  UserStatus,
} from './auth';

export interface AdminSummary {
  pendingOrganizations: number;
  approvedOrganizations: number;
  rejectedOrganizations: number;
  suspendedOrganizations: number;
  activeUsers: number;
  lockedUsers: number;
}

export interface AdminOrganization {
  id: number;
  name: string;
  taxCode: string;
  type: OrganizationType;
  status: OrganizationStatus;
  address: string | null;
  contactPerson: string | null;
  email: string;
  phone: string | null;
  categories: string | null;
  productsServices: string | null;
  capabilities: string | null;
  rejectionReason: string | null;
  isDemoData: boolean;
  userCount: number;
  certificates: AttachmentSummary[];
  createdAt: string;
  updatedAt: string;
}

export interface AdminUser {
  id: number;
  orgId: number;
  orgName: string;
  orgType: OrganizationType | null;
  orgStatus: OrganizationStatus | null;
  fullName: string;
  email: string;
  phone: string | null;
  role: UserRole;
  status: UserStatus;
  createdAt: string;
}

export interface AdminAuditLog {
  id: number;
  actorUserId: number | null;
  actorEmail: string | null;
  actorOrgId: number | null;
  actorOrgName: string | null;
  actorRole: string | null;
  action: string;
  targetType: string | null;
  targetId: number | null;
  metadataJson: string | null;
  ipAddress: string | null;
  createdAt: string;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
