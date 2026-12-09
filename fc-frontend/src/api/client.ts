// Thin fetch wrapper. Every request carries the X-User-Id header.
//
// DEV ONLY: in production the api-gateway validates the JWT and injects X-User-Id,
// so the browser must never send it. When the gateway and user-service login exist,
// replace getUserId() with a bearer token from the login response and delete the header.

const USER_KEY = 'fc.userId';

// Empty string = same origin (Vite proxies /api in dev). Set VITE_API_BASE_URL for other setups.
const BASE_URL: string = import.meta.env.VITE_API_BASE_URL ?? '';

export class ApiError extends Error {
  readonly status: number;

  constructor(status: number, message: string) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
  }
}

export function getUserId(): string | null {
  return localStorage.getItem(USER_KEY);
}

export function setUserId(userId: string): void {
  localStorage.setItem(USER_KEY, userId);
}

export function clearUserId(): void {
  localStorage.removeItem(USER_KEY);
}

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PATCH' | 'DELETE';
  body?: unknown;
  query?: Record<string, string | number>;
}

export async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { method = 'GET', body, query } = options;

  const url = new URL(`${BASE_URL}${path}`, window.location.origin);
  if (query) {
    Object.entries(query).forEach(([key, value]) => url.searchParams.set(key, String(value)));
  }

  const headers: Record<string, string> = { Accept: 'application/json' };
  const userId = getUserId();
  if (userId) {
    headers['X-User-Id'] = userId;
  }
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }

  let response: Response;
  try {
    response = await fetch(url, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError(0, 'Cannot reach the server. Check that the backend is running.');
  }

  if (!response.ok) {
    throw new ApiError(response.status, await readErrorMessage(response));
  }

  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

async function readErrorMessage(response: Response): Promise<string> {
  try {
    const data = (await response.json()) as { message?: string };
    if (data.message) {
      return data.message;
    }
  } catch {
    // Response had no JSON body; fall through to a generic message.
  }
  switch (response.status) {
    case 403:
      return 'You do not have access to this resource.';
    case 404:
      return 'Not found.';
    default:
      return `Request failed (${response.status}).`;
  }
}
