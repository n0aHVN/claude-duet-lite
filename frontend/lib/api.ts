import { cookies } from "next/headers";

const BACKEND_URL = process.env.BACKEND_URL ?? "http://localhost:8080";

export type BackendHealth = "UP" | "DOWN" | "UNREACHABLE";

/** Server-side only, so the browser never calls the backend directly and no CORS is needed. */
export async function getBackendHealth(): Promise<BackendHealth> {
  try {
    const res = await fetch(`${BACKEND_URL}/actuator/health`, {
      cache: "no-store",
      signal: AbortSignal.timeout(2000),
    });
    const body: { status?: string } = await res.json();
    return body.status === "UP" ? "UP" : "DOWN";
  } catch {
    return "UNREACHABLE";
  }
}

export type Access = "GRANTED" | "MISSING";

export type Connection =
  | { signedIn: false }
  | {
      signedIn: true;
      email: string;
      status: "ACTIVE" | "REAUTH_REQUIRED";
      gmail: Access;
      calendar: Access;
      csrf: { header: string; token: string };
    };

/** The backend's session cookie. Localhost ports share cookies, so Next.js receives it too. */
export const SESSION_COOKIE = "SESSION";

/** The only link that the browser opens on the backend itself. */
export const SIGN_IN_URL = `${BACKEND_URL}/oauth2/authorization/google`;

async function callWithSession(path: string, init: RequestInit = {}): Promise<Response> {
  const session = (await cookies()).get(SESSION_COOKIE);
  const headers = new Headers(init.headers);
  if (session) headers.set("Cookie", `${SESSION_COOKIE}=${session.value}`);
  return fetch(`${BACKEND_URL}${path}`, {
    ...init,
    headers,
    cache: "no-store",
    // Disconnecting waits for Google, which the backend limits to 15 seconds
    signal: AbortSignal.timeout(20_000),
  });
}

/** Null when the backend cannot be reached or fails. */
export async function getConnection(): Promise<Connection | null> {
  await cookies(); // outside the try block: Next.js uses it to postpone rendering
  try {
    const res = await callWithSession("/api/connection");
    return res.ok ? await res.json() : null;
  } catch {
    return null;
  }
}

async function change(method: "POST" | "DELETE", path: string): Promise<Response> {
  const connection = await getConnection();
  if (!connection) throw new Error("Backend unreachable");
  const headers: Record<string, string> = connection.signedIn
    ? { [connection.csrf.header]: connection.csrf.token }
    : {};
  const res = await callWithSession(path, { method, headers });
  // 401 means the session had already ended, which is what the caller wanted
  if (!res.ok && res.status !== 401) throw new Error(`Backend returned ${res.status}`);
  return res;
}

export async function signOut(): Promise<void> {
  await change("POST", "/api/session/sign-out");
}

export type DisconnectResult = "REVOKED" | "NOT_CONFIRMED" | "SIGNED_OUT";

export async function disconnectGoogle(): Promise<DisconnectResult> {
  const res = await change("DELETE", "/api/connection");
  if (res.status === 401) return "SIGNED_OUT";
  const body: { googleRevoked: boolean } = await res.json();
  return body.googleRevoked ? "REVOKED" : "NOT_CONFIRMED";
}
