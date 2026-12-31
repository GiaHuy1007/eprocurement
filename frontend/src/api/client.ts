import type { ApiErrorBody, AttachmentEntityType, AttachmentSummary } from '../types/auth';

const TOKEN_STORAGE_KEY = 'eproc_access_token';

export function getStoredToken(): string | null {
  return localStorage.getItem(TOKEN_STORAGE_KEY);
}

export function setStoredToken(token: string): void {
  localStorage.setItem(TOKEN_STORAGE_KEY, token);
}

export function clearStoredToken(): void {
  localStorage.removeItem(TOKEN_STORAGE_KEY);
}

export class ApiClientError extends Error {
  status: number;
  code: string;
  fieldErrors?: Record<string, string>;

  constructor(body: ApiErrorBody) {
    super(body.message || 'Đã xảy ra lỗi khi gọi API.');
    this.name = 'ApiClientError';
    this.status = body.status;
    this.code = body.code;
    this.fieldErrors = body.fieldErrors;
  }
}

async function parseError(response: Response): Promise<ApiClientError> {
  try {
    const body = (await response.json()) as ApiErrorBody;
    return new ApiClientError({
      status: body.status ?? response.status,
      code: body.code ?? 'HTTP_ERROR',
      message: body.message ?? `Yêu cầu thất bại (${response.status}).`,
      fieldErrors: body.fieldErrors,
    });
  } catch {
    return new ApiClientError({
      status: response.status,
      code: 'HTTP_ERROR',
      message: `Yêu cầu thất bại (${response.status}).`,
    });
  }
}

export async function apiRequest<T>(path: string, options: RequestInit = {}): Promise<T> {
  const token = getStoredToken();
  const headers = new Headers(options.headers);
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }
  if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  const response = await fetch(path, { ...options, headers });
  if (!response.ok) {
    throw await parseError(response);
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

export async function apiUploadFile(
  entityType: AttachmentEntityType,
  entityId: number,
  file: File,
): Promise<AttachmentSummary> {
  const formData = new FormData();
  formData.append('entityType', entityType);
  formData.append('entityId', String(entityId));
  formData.append('file', file);
  return apiRequest<AttachmentSummary>('/api/files/upload', {
    method: 'POST',
    body: formData,
  });
}

export async function apiDownloadFile(fileId: number, fallbackFilename: string): Promise<void> {
  const token = getStoredToken();
  const headers = new Headers();
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }
  const response = await fetch(`/api/files/${fileId}/download`, { headers });
  if (!response.ok) {
    throw await parseError(response);
  }
  const blob = await response.blob();
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = fallbackFilename;
  document.body.appendChild(anchor);
  anchor.click();
  anchor.remove();
  URL.revokeObjectURL(url);
}
