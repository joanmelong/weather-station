import type {
  ApiErrorBody,
  Credentials,
  MeasurementPage,
} from './types';

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;

  constructor(status: number, body: ApiErrorBody | null) {
    super(body?.message || `La requête a échoué (${status}).`);
    this.status = status;
    this.code = body?.code || 'HTTP_ERROR';
  }
}

function basicToken(credentials: Credentials): string {
  const bytes = new TextEncoder().encode(`${credentials.username}:${credentials.password}`);
  let binary = '';
  bytes.forEach((byte) => { binary += String.fromCharCode(byte); });
  return btoa(binary);
}

export async function apiRequest<T>(path: string, credentials: Credentials, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  headers.set('Authorization', `Basic ${basicToken(credentials)}`);
  headers.set('Accept', headers.get('Accept') || 'application/json');
  if (init.body && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json');

  const response = await fetch(path, { ...init, headers, cache: 'no-store' });
  if (!response.ok) {
    let body: ApiErrorBody | null = null;
    try { body = await response.json() as ApiErrorBody; } catch { /* proxy or server returned no JSON body */ }
    throw new ApiError(response.status, body);
  }
  if (response.status === 204) return undefined as T;
  return response.json() as Promise<T>;
}

export function queryString(values: Record<string, string | number | null | undefined>): string {
  const params = new URLSearchParams();
  Object.entries(values).forEach(([key, value]) => {
    if (value !== null && value !== undefined && value !== '') params.set(key, String(value));
  });
  const query = params.toString();
  return query ? `?${query}` : '';
}

export async function exportMeasurements(
  credentials: Credentials,
  filters: Record<string, string | number | null | undefined>,
  format: 'csv' | 'xls',
): Promise<void> {
  const query = queryString({ ...filters, format });
  const response = await fetch(`/api/v1/measurements/export${query}`, {
    headers: { Authorization: `Basic ${basicToken(credentials)}` },
    cache: 'no-store',
  });
  if (!response.ok) {
    let body: ApiErrorBody | null = null;
    try { body = await response.json() as ApiErrorBody; } catch { /* see fallback below */ }
    throw new ApiError(response.status, body);
  }
  const blob = await response.blob();
  const disposition = response.headers.get('Content-Disposition') || '';
  const filename = disposition.match(/filename="?([^";]+)"?/i)?.[1] || `weather-measurements.${format}`;
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.append(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

export function toMeasurementQuery(filters: {
  source?: string;
  parameter?: string;
  dataKind?: string;
  quality?: string;
  from?: string;
  to?: string;
  size?: number;
}): string {
  return queryString({
    ...filters,
    page: 0,
    size: filters.size ?? 200,
    sortBy: 'observedAt',
    direction: 'desc',
  });
}

export type ApiPage = MeasurementPage;
