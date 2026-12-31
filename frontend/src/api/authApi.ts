import { apiRequest } from './client';
import type {
  AuthResponse,
  ForgotPasswordPayload,
  LoginPayload,
  MessageResponse,
  RegisterBuyerPayload,
  RegisterSupplierPayload,
  ResetPasswordPayload,
  UserProfile,
} from '../types/auth';

export function registerBuyer(payload: RegisterBuyerPayload): Promise<AuthResponse> {
  return apiRequest<AuthResponse>('/api/auth/register/buyer', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function registerSupplier(payload: RegisterSupplierPayload): Promise<AuthResponse> {
  return apiRequest<AuthResponse>('/api/auth/register/supplier', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function login(payload: LoginPayload): Promise<AuthResponse> {
  return apiRequest<AuthResponse>('/api/auth/login', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function logout(): Promise<void> {
  return apiRequest<void>('/api/auth/logout', { method: 'POST' });
}

export function getMe(): Promise<UserProfile> {
  return apiRequest<UserProfile>('/api/auth/me');
}

export function forgotPassword(payload: ForgotPasswordPayload): Promise<MessageResponse> {
  return apiRequest<MessageResponse>('/api/auth/forgot-password', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function resetPassword(payload: ResetPasswordPayload): Promise<MessageResponse> {
  return apiRequest<MessageResponse>('/api/auth/reset-password', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}
