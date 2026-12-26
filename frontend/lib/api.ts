import { cookies } from "next/headers";
import { problemFrom, type Route, type RunReply, type SavedConversation, type SendResult } from "./conversation";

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

// Disconnecting waits for Google, which the backend limits to 15 seconds
const DEFAULT_TIMEOUT_MS = 20_000;

// A run makes at most two model calls of 65 seconds
const RUN_TIMEOUT_MS = 150_000;

async function callWithSession(
  path: string,
  init: RequestInit = {},
  timeoutMs = DEFAULT_TIMEOUT_MS,
): Promise<Response> {
  const session = (await cookies()).get(SESSION_COOKIE);
  const headers = new Headers(init.headers);
  if (session) headers.set("Cookie", `${SESSION_COOKIE}=${session.value}`);
  return fetch(`${BACKEND_URL}${path}`, {
    ...init,
    headers,
    cache: "no-store",
    signal: AbortSignal.timeout(timeoutMs),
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

/** The latest conversation, null when there is none yet, or "FAILED" when the backend did not give it. */
export async function getLatestConversation(): Promise<SavedConversation | null | "FAILED"> {
  await cookies(); // outside the try block, as in getConnection
  try {
    const res = await callWithSession("/api/conversations/latest");
    if (res.status === 204) return null;
    if (!res.ok) return "FAILED";
    const { id, messages }: SavedConversation = await res.json();
    // Only what the page shows goes to the browser
    return {
      id,
      messages: messages.map(({ request, reply, status, stopReason, route }) => ({
        request,
        reply,
        status,
        stopReason,
        route: routeOf(route),
      })),
    };
  } catch {
    return "FAILED";
  }
}

function routeOf(route: Route | null): Route | null {
  return route && { selectedPattern: route.selectedPattern, workflow: route.workflow ?? null, reason: route.reason };
}

/** Starts a run and waits until it has ended. Without {@link conversationId} it starts a new conversation. */
export async function startRun(request: string, conversationId: string | null): Promise<SendResult> {
  const connection = await getConnection();
  if (!connection) return { problem: "UNREACHABLE" };
  if (!connection.signedIn) return { problem: "SIGNED_OUT" };
  try {
    const res = await callWithSession(
      "/api/runs",
      {
        method: "POST",
        headers: { "Content-Type": "application/json", [connection.csrf.header]: connection.csrf.token },
        body: JSON.stringify({ request, conversationId }),
      },
      RUN_TIMEOUT_MS,
    );
    if (!res.ok) {
      const error: { code?: string } | null = await res.json().catch(() => null);
      return { problem: problemFrom(res.status, error?.code) };
    }
    const run: RunReply = await res.json();
    return {
      run: {
        conversationId: run.conversationId,
        status: run.status,
        stopReason: run.stopReason,
        reply: run.reply ?? "",
        route: routeOf(run.route),
      },
    };
  } catch {
    // The request was sent, so the run may have been handled
    return { problem: "NO_REPLY" };
  }
}
