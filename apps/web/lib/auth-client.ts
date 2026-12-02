import { ApiError, type ProblemDetail } from "./api-client";
import { env } from "./env";

export interface UserSummary {
  id: string;
  email: string;
  username: string;
  emailVerified: boolean;
  active: boolean;
  roles: string[];
  createdAt: string;
}

export interface AuthTokenResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: UserSummary;
}

export interface ApiEnvelope<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
}

// Access token lives strictly in memory — never localStorage or sessionStorage.
let inMemoryAccessToken: string | null = null;
let inflightRefresh: Promise<AuthTokenResponse | null> | null = null;

export function getAccessToken(): string | null {
  return inMemoryAccessToken;
}

export function setAccessToken(token: string | null): void {
  inMemoryAccessToken = token;
}

export function clearInMemorySession(): void {
  inMemoryAccessToken = null;
  if (typeof document !== "undefined") {
    document.cookie = "algolevel_session=; Path=/; Max-Age=0; SameSite=Lax";
  }
}

export function markSessionHintCookie(): void {
  if (typeof document !== "undefined") {
    document.cookie = "algolevel_session=1; Path=/; Max-Age=1209600; SameSite=Lax";
  }
}

function readCookie(name: string): string | null {
  if (typeof document === "undefined") {
    return null;
  }
  const match = document.cookie.match(new RegExp(`(?:^|; )${name}=([^;]*)`));
  return match ? decodeURIComponent(match[1]) : null;
}

export async function ensureCsrfToken(): Promise<string | null> {
  const existing = readCookie("XSRF-TOKEN");
  if (existing) {
    return existing;
  }
  try {
    const res = await fetch(`${env.NEXT_PUBLIC_API_URL}/api/v1/auth/csrf`, {
      method: "GET",
      credentials: "include",
      headers: { Accept: "application/json" },
    });
    if (!res.ok) {
      return null;
    }
    const json = (await res.json()) as ApiEnvelope<{ token: string }>;
    return json.data?.token ?? readCookie("XSRF-TOKEN");
  } catch {
    return null;
  }
}

export async function silentRefresh(): Promise<AuthTokenResponse | null> {
  if (inflightRefresh) {
    return inflightRefresh;
  }
  inflightRefresh = (async () => {
    try {
      const csrfToken = await ensureCsrfToken();
      const headers = new Headers({
        Accept: "application/json",
        "Content-Type": "application/json",
      });
      if (csrfToken) {
        headers.set("X-XSRF-TOKEN", csrfToken);
      }

      const response = await fetch(`${env.NEXT_PUBLIC_API_URL}/api/v1/auth/refresh`, {
        method: "POST",
        credentials: "include",
        headers,
      });

      if (!response.ok) {
        clearInMemorySession();
        return null;
      }

      const envelope = (await response.json()) as ApiEnvelope<AuthTokenResponse>;
      inMemoryAccessToken = envelope.data.accessToken;
      markSessionHintCookie();
      return envelope.data;
    } catch {
      clearInMemorySession();
      return null;
    } finally {
      inflightRefresh = null;
    }
  })();

  return inflightRefresh;
}

async function parseError(response: Response): Promise<ApiError> {
  let problem: ProblemDetail | undefined;
  try {
    problem = (await response.json()) as ProblemDetail;
  } catch {
    // ignore non-JSON body
  }
  const message =
    problem?.detail || problem?.title || `Request failed with status ${response.status}`;
  return new ApiError(message, response.status, problem);
}

export async function authFetch<T>(
  endpoint: string,
  options: RequestInit = {},
  retryOnUnauthorized = true
): Promise<T> {
  const requestId =
    typeof crypto !== "undefined" && crypto.randomUUID ? crypto.randomUUID() : `req-${Date.now()}`;

  const headers = new Headers(options.headers || {});
  if (!headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  if (!headers.has("Accept")) {
    headers.set("Accept", "application/json");
  }
  headers.set("X-Request-Id", requestId);

  if (inMemoryAccessToken && !headers.has("Authorization")) {
    headers.set("Authorization", `Bearer ${inMemoryAccessToken}`);
  }

  const url = `${env.NEXT_PUBLIC_API_URL}${endpoint.startsWith("/") ? endpoint : `/${endpoint}`}`;
  const response = await fetch(url, {
    ...options,
    credentials: "include",
    headers,
  });

  if (response.status === 401 && retryOnUnauthorized) {
    const refreshed = await silentRefresh();
    if (refreshed?.accessToken) {
      headers.set("Authorization", `Bearer ${refreshed.accessToken}`);
      const retryResponse = await fetch(url, {
        ...options,
        credentials: "include",
        headers,
      });
      if (!retryResponse.ok) {
        throw await parseError(retryResponse);
      }
      return (await retryResponse.json()) as T;
    }
  }

  if (!response.ok) {
    throw await parseError(response);
  }

  return (await response.json()) as T;
}
