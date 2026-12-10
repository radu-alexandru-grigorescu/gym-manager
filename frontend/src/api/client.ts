/**
 * Fetch wrapper for the Gym Manager Spring Boot API.
 *
 * - Same origin: in development Vite proxies /api to the backend.
 * - Session cookie auth (Spring Security), sent automatically.
 * - CSRF: Spring sets an XSRF-TOKEN cookie; it is echoed back as X-XSRF-TOKEN.
 * - Errors are { message } JSON and are thrown as ApiError.
 */

export class ApiError extends Error {
  constructor(message: string, public status: number) {
    super(message);
  }
}

let onUnauthorized: (() => void) | null = null;
/** Called when an API call answers 401 (session expired). */
export const setUnauthorizedHandler = (fn: (() => void) | null) => { onUnauthorized = fn; };

function csrfToken(): string | null {
  const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
  return match ? decodeURIComponent(match[1]) : null;
}

type Query = Record<string, string | number | boolean | undefined>;

async function request<T>(method: string, path: string, body?: unknown, query?: Query): Promise<T> {
  const url = new URL(path, window.location.origin);
  for (const [k, v] of Object.entries(query ?? {})) if (v !== undefined) url.searchParams.set(k, String(v));

  const headers: Record<string, string> = { Accept: 'application/json' };
  const token = csrfToken();
  if (token && method !== 'GET') headers['X-XSRF-TOKEN'] = token;

  let payload: BodyInit | undefined;
  if (body instanceof URLSearchParams) payload = body;
  else if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    payload = JSON.stringify(body);
  }

  const res = await fetch(url, { method, headers, body: payload, credentials: 'same-origin' });

  if (!res.ok) {
    if (res.status === 401 && !path.startsWith('/api/auth/') && onUnauthorized) onUnauthorized();
    let message = res.statusText || `HTTP ${res.status}`;
    try {
      const data = await res.json();
      if (data?.message) message = data.message;
    } catch { /* not JSON */ }
    throw new ApiError(message, res.status);
  }
  if (res.status === 204) return undefined as T;
  const text = await res.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

export const api = {
  get: <T>(path: string, query?: Query) => request<T>('GET', path, undefined, query),
  post: <T>(path: string, body?: unknown) => request<T>('POST', path, body),
  put: <T>(path: string, body?: unknown) => request<T>('PUT', path, body),
  delete: <T>(path: string) => request<T>('DELETE', path),
};
