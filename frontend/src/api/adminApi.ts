import { apiRequest } from './client';
import type {
  AdminAuditLog,
  AdminOrganization,
  AdminSummary,
  AdminUser,
  PageResponse,
} from '../types/admin';
import type { OrganizationStatus, OrganizationType, UserRole, UserStatus } from '../types/auth';

function toQuery(params: Record<string, string | number | undefined>): string {
  const search = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== '') {
      search.set(key, String(value));
    }
  });
  const qs = search.toString();
  return qs ? `?${qs}` : '';
}

export function getAdminSummary(): Promise<AdminSummary> {
  return apiRequest<AdminSummary>('/api/admin/summary');
}

export function listAdminOrganizations(filters?: {
  status?: OrganizationStatus;
  type?: OrganizationType;
  q?: string;
}): Promise<AdminOrganization[]> {
  return apiRequest<AdminOrganization[]>(
    `/api/admin/organizations${toQuery({
      status: filters?.status,
      type: filters?.type,
      q: filters?.q,
    })}`,
  );
}

export function approveOrganization(orgId: number): Promise<AdminOrganization> {
  return apiRequest<AdminOrganization>(`/api/admin/organizations/${orgId}/approve`, {
    method: 'PATCH',
  });
}

export function rejectOrganization(orgId: number, reason: string): Promise<AdminOrganization> {
  return apiRequest<AdminOrganization>(`/api/admin/organizations/${orgId}/reject`, {
    method: 'PATCH',
    body: JSON.stringify({ reason }),
  });
}

export function suspendOrganization(orgId: number, reason?: string): Promise<AdminOrganization> {
  return apiRequest<AdminOrganization>(`/api/admin/organizations/${orgId}/suspend`, {
    method: 'PATCH',
    body: JSON.stringify({ reason: reason ?? '' }),
  });
}

export function listAdminUsers(filters?: {
  status?: UserStatus;
  role?: UserRole;
  q?: string;
}): Promise<AdminUser[]> {
  return apiRequest<AdminUser[]>(
    `/api/admin/users${toQuery({
      status: filters?.status,
      role: filters?.role,
      q: filters?.q,
    })}`,
  );
}

export function lockUser(userId: number): Promise<AdminUser> {
  return apiRequest<AdminUser>(`/api/admin/users/${userId}/lock`, {
    method: 'PATCH',
  });
}

export function unlockUser(userId: number): Promise<AdminUser> {
  return apiRequest<AdminUser>(`/api/admin/users/${userId}/unlock`, {
    method: 'PATCH',
  });
}

export function listAdminAuditLogs(params?: {
  action?: string;
  page?: number;
  size?: number;
}): Promise<PageResponse<AdminAuditLog>> {
  return apiRequest<PageResponse<AdminAuditLog>>(
    `/api/admin/audit-logs${toQuery({
      action: params?.action,
      page: params?.page ?? 0,
      size: params?.size ?? 20,
    })}`,
  );
}
