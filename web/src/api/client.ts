// Thin fetch wrapper. Access token lives in memory only (never localStorage — XSS);
// the refresh token is an httpOnly cookie scoped to /api/v1/auth that the browser
// attaches automatically on the refresh call.
let accessToken: string | null = null;

export function setAccessToken(token: string | null) {
  accessToken = token;
}

export function getAccessToken() {
  return accessToken;
}

export class ApiError extends Error {
  constructor(
    public status: number,
    detail: string,
  ) {
    super(detail);
  }
}

async function rawRequest(path: string, options: RequestInit): Promise<Response> {
  const headers = new Headers(options.headers);
  headers.set("Content-Type", "application/json");
  if (accessToken) headers.set("Authorization", `Bearer ${accessToken}`);
  return fetch(`/api/v1${path}`, { ...options, headers });
}

let refreshInFlight: Promise<import("./types").AuthResponse | null> | null = null;

/**
 * Single-flight: every caller shares one in-flight refresh. Refresh tokens rotate with reuse
 * detection, so two parallel refreshes present the same token twice — the server treats that
 * as theft and revokes the whole family, logging the user out. Parallel callers are the norm:
 * StrictMode double-runs the boot effect, and when the 15-min access token expires every
 * active query 401s at once.
 */
export function refreshAccessToken(): Promise<import("./types").AuthResponse | null> {
  refreshInFlight ??= doRefresh().finally(() => {
    refreshInFlight = null;
  });
  return refreshInFlight;
}

async function doRefresh(): Promise<import("./types").AuthResponse | null> {
  const response = await fetch("/api/v1/auth/refresh", { method: "POST" });
  if (!response.ok) {
    setAccessToken(null);
    return null;
  }
  const body = (await response.json()) as import("./types").AuthResponse;
  setAccessToken(body.accessToken);
  return body;
}

export async function api<T>(path: string, options: RequestInit = {}): Promise<T> {
  let response = await rawRequest(path, options);
  // Access tokens live 15 minutes; on the first 401, rotate via the refresh cookie and retry.
  if (response.status === 401 && !path.startsWith("/auth/")) {
    const refreshed = await refreshAccessToken();
    if (refreshed) response = await rawRequest(path, options);
  }
  if (!response.ok) {
    const detail = await response
      .json()
      .then((p: { detail?: string }) => p.detail ?? response.statusText)
      .catch(() => response.statusText);
    throw new ApiError(response.status, detail);
  }
  // Not only 204: e.g. POST /feedback answers 201 Created with no body.
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}
