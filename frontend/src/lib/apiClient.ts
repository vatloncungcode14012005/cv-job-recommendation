import type { ApiErrorPayload, FieldErrorDetail, TokenResponse } from '../types/api';
import { mapErrorCodeToMessage } from './messages';

const TOKEN_STORAGE_KEY = 'agy_cv_tokens';

export interface StoredTokens {
  accessToken: string;
  refreshToken: string;
}

export class ApiClientError extends Error {
  status: number;
  code: string;
  userMessage: string;
  details: FieldErrorDetail[];
  traceId?: string;

  constructor(
    status: number,
    code: string,
    userMessage: string,
    details: FieldErrorDetail[] = [],
    traceId?: string
  ) {
    super(userMessage);
    this.name = 'ApiClientError';
    this.status = status;
    this.code = code;
    this.userMessage = userMessage;
    this.details = details;
    this.traceId = traceId;
  }
}

export function getStoredTokens(): StoredTokens | null {
  try {
    const raw = localStorage.getItem(TOKEN_STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as Partial<StoredTokens>;
    if (!parsed.accessToken || !parsed.refreshToken) return null;
    return {
      accessToken: parsed.accessToken,
      refreshToken: parsed.refreshToken,
    };
  } catch {
    return null;
  }
}

export function saveStoredTokens(tokens: StoredTokens): void {
  localStorage.setItem(TOKEN_STORAGE_KEY, JSON.stringify(tokens));
}

export function clearStoredTokens(): void {
  localStorage.removeItem(TOKEN_STORAGE_KEY);
}

type AuthFailureListener = () => void;
const authFailureListeners = new Set<AuthFailureListener>();

export function subscribeAuthFailure(listener: AuthFailureListener): () => void {
  authFailureListeners.add(listener);
  return () => {
    authFailureListeners.delete(listener);
  };
}

function notifyAuthFailure(): void {
  authFailureListeners.forEach((listener) => listener());
}

let inFlightRefresh: Promise<StoredTokens | null> | null = null;

async function refreshAccessToken(): Promise<StoredTokens | null> {
  if (inFlightRefresh) {
    return inFlightRefresh;
  }
  const current = getStoredTokens();
  if (!current?.refreshToken) {
    return null;
  }

  inFlightRefresh = (async () => {
    try {
      const response = await fetch('/api/v1/auth/refresh', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken: current.refreshToken }),
      });
      if (!response.ok) {
        clearStoredTokens();
        notifyAuthFailure();
        return null;
      }
      const data = (await response.json()) as TokenResponse;
      const updated: StoredTokens = {
        accessToken: data.accessToken,
        refreshToken: data.refreshToken,
      };
      saveStoredTokens(updated);
      return updated;
    } catch {
      clearStoredTokens();
      notifyAuthFailure();
      return null;
    } finally {
      inFlightRefresh = null;
    }
  })();

  return inFlightRefresh;
}

function generateTraceId(): string {
  const bytes = new Uint8Array(8);
  crypto.getRandomValues(bytes);
  return Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('');
}

async function parseErrorResponse(response: Response): Promise<ApiClientError> {
  const headerTraceId = response.headers.get('X-Trace-Id') ?? undefined;
  let payload: Partial<ApiErrorPayload> | null = null;
  try {
    payload = (await response.json()) as Partial<ApiErrorPayload>;
  } catch {
    payload = null;
  }

  const code = payload?.error?.code ?? `HTTP_${response.status}`;
  const rawMessage = payload?.error?.message ?? response.statusText;
  const details = payload?.error?.details ?? [];
  const traceId = payload?.traceId ?? headerTraceId;
  const userMessage = mapErrorCodeToMessage(code, rawMessage);

  return new ApiClientError(response.status, code, userMessage, details, traceId);
}

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  body?: unknown;
  formData?: FormData;
  skipAuthRefresh?: boolean;
}

async function executeFetch(path: string, options: RequestOptions = {}, retried = false): Promise<Response> {
  const headers = new Headers();
  headers.set('X-Trace-Id', generateTraceId());

  const tokens = getStoredTokens();
  if (tokens?.accessToken) {
    headers.set('Authorization', `Bearer ${tokens.accessToken}`);
  }

  let fetchBody: BodyInit | undefined;
  if (options.formData) {
    fetchBody = options.formData;
  } else if (options.body !== undefined) {
    headers.set('Content-Type', 'application/json');
    fetchBody = JSON.stringify(options.body);
  }

  const response = await fetch(path, {
    method: options.method ?? 'GET',
    headers,
    body: fetchBody,
  });

  if (
    response.status === 401 &&
    !retried &&
    !options.skipAuthRefresh &&
    tokens?.refreshToken &&
    !path.startsWith('/api/v1/auth/login') &&
    !path.startsWith('/api/v1/auth/refresh')
  ) {
    const refreshed = await refreshAccessToken();
    if (refreshed) {
      return executeFetch(path, options, true);
    }
  }

  if (!response.ok) {
    throw await parseErrorResponse(response);
  }

  return response;
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const response = await executeFetch(path, options);
  if (response.status === 204) {
    return undefined as T;
  }
  const text = await response.text();
  if (!text) {
    return undefined as T;
  }
  return JSON.parse(text) as T;
}

export const apiClient = {
  get: <T>(path: string) => apiRequest<T>(path, { method: 'GET' }),
  post: <T>(path: string, body?: unknown, skipAuthRefresh = false) =>
    apiRequest<T>(path, { method: 'POST', body, skipAuthRefresh }),
  put: <T>(path: string, body?: unknown) => apiRequest<T>(path, { method: 'PUT', body }),
  patch: <T>(path: string, body?: unknown) => apiRequest<T>(path, { method: 'PATCH', body }),
  del: <T = void>(path: string) => apiRequest<T>(path, { method: 'DELETE' }),
  uploadForm: <T>(path: string, formData: FormData) =>
    apiRequest<T>(path, { method: 'POST', formData }),

  async downloadFile(path: string): Promise<{ blob: Blob; fileName: string; contentType: string }> {
    const response = await executeFetch(path, { method: 'GET' });
    const blob = await response.blob();
    const contentType = response.headers.get('Content-Type') ?? 'application/octet-stream';
    const disposition = response.headers.get('Content-Disposition') ?? '';
    let fileName = 'cv-file';
    const utf8Match = /filename\*=UTF-8''([^;]+)/i.exec(disposition);
    const plainMatch = /filename="?([^";]+)"?/i.exec(disposition);
    if (utf8Match?.[1]) {
      fileName = decodeURIComponent(utf8Match[1]);
    } else if (plainMatch?.[1]) {
      fileName = plainMatch[1];
    }
    return { blob, fileName, contentType };
  },
};

export function triggerBlobDownload(blob: Blob, fileName: string): void {
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = fileName;
  document.body.appendChild(anchor);
  anchor.click();
  anchor.remove();
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}

