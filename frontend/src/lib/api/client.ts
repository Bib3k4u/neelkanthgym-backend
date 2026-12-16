import { API_URL } from "@/lib/config";
import { ApiError, type FieldError } from "./errors";
import type { AuthResponse } from "./types";

/**
 * Tiny fetch wrapper for the CRM API.
 *
 * - The short-lived access token lives only in memory (never localStorage).
 * - A 401 triggers ONE shared refresh (via the HttpOnly cookie) and a single retry.
 * - Refreshes are single-flight: React Strict Mode, parallel requests and re-renders can all ask
 *   at once, but only one network call is made. The backend treats a re-used refresh token as
 *   theft and ends the session, so this matters.
 */

let accessToken: string | null = null;
let refreshInFlight: Promise<AuthResponse | null> | null = null;
let sessionExpiredHandler: (() => void) | null = null;

export const session = {
  setToken(token: string | null) {
    accessToken = token;
  },
  getToken() {
    return accessToken;
  },
  onExpired(handler: (() => void) | null) {
    sessionExpiredHandler = handler;
  },
};

type Query = Record<string, string | number | boolean | undefined | null>;

interface RequestOptions {
  method?: "GET" | "POST" | "PUT" | "DELETE";
  body?: unknown;
  query?: Query;
  /** false for sign-in/refresh/logout, which must not attach a token or trigger a refresh. */
  authenticated?: boolean;
  signal?: AbortSignal;
}

function buildUrl(path: string, query?: Query): string {
  const url = new URL(`${API_URL}${path}`);
  if (query) {
    for (const [key, value] of Object.entries(query)) {
      if (value !== undefined && value !== null && value !== "") {
        url.searchParams.set(key, String(value));
      }
    }
  }
  return url.toString();
}

async function toApiError(response: Response): Promise<ApiError> {
  let problem: { detail?: string; code?: string; requestId?: string; errors?: FieldError[] } = {};
  try {
    problem = await response.json();
  } catch {
    // non-JSON error body (e.g. a proxy page): fall back to the status text
  }
  return new ApiError({
    status: response.status,
    code: problem.code ?? "HTTP_ERROR",
    message: problem.detail ?? response.statusText ?? "Request failed",
    fieldErrors: problem.errors,
    requestId: problem.requestId,
  });
}

async function send(path: string, options: RequestOptions): Promise<Response> {
  const headers: Record<string, string> = { Accept: "application/json" };
  if (options.body !== undefined) {
    headers["Content-Type"] = "application/json";
  }
  if (options.authenticated !== false && accessToken) {
    headers.Authorization = `Bearer ${accessToken}`;
  }
  return fetch(buildUrl(path, options.query), {
    method: options.method ?? "GET",
    headers,
    body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
    credentials: "include",
    signal: options.signal,
  });
}

/** Exchanges the refresh cookie for a new access token. Null means "not signed in". */
export function refreshSession(): Promise<AuthResponse | null> {
  refreshInFlight ??= (async () => {
    try {
      const response = await send("/api/v1/auth/refresh", { method: "POST", authenticated: false });
      if (response.status === 401) {
        accessToken = null;
        return null;
      }
      if (!response.ok) {
        throw await toApiError(response);
      }
      const auth = (await response.json()) as AuthResponse;
      accessToken = auth.accessToken;
      return auth;
    } finally {
      refreshInFlight = null;
    }
  })();
  return refreshInFlight;
}

export async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  let response = await send(path, options);

  if (response.status === 401 && options.authenticated !== false) {
    const renewed = await refreshSession();
    if (renewed) {
      response = await send(path, options);
    } else {
      sessionExpiredHandler?.();
    }
  }
  if (!response.ok) {
    throw await toApiError(response);
  }
  return response.status === 204 ? (undefined as T) : ((await response.json()) as T);
}

export const api = {
  get: <T>(path: string, query?: Query, signal?: AbortSignal) => request<T>(path, { query, signal }),
  post: <T>(path: string, body?: unknown) => request<T>(path, { method: "POST", body }),
  put: <T>(path: string, body?: unknown) => request<T>(path, { method: "PUT", body }),
  delete: <T = void>(path: string) => request<T>(path, { method: "DELETE" }),
};
