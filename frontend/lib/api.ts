import { cookies } from "next/headers";
import {
  type ArrivedMessage,
  problemFrom,
  type Route,
  type RunReply,
  type SavedConversation,
  type SavedMessage,
  type SendResult,
  type Source,
  type Worker,
} from "./conversation";
import { type Card, cardProblemFrom, type CardResult } from "./card";
import type { EventCheck, EventInput, EventProblem } from "./events";
import { type OpenedSource, type SourceResult } from "./source";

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
      sending: Access;
      calendar: Access;
      creating: Access;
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

// Sending is limited to 30 seconds, and after an unclear answer the backend looks in the Sent folder
const APPROVAL_TIMEOUT_MS = 90_000;

// One read of Gmail, which the backend limits itself
const SOURCE_TIMEOUT_MS = 40_000;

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
    return { id, messages: messages.map(messageOf) };
  } catch {
    return "FAILED";
  }
}

/** App messages that no page has shown yet, oldest first. Null when the backend did not give them. */
export async function getNewMessages(): Promise<ArrivedMessage[] | null> {
  await cookies(); // outside the try block, as in getConnection
  try {
    const res = await callWithSession("/api/messages");
    if (!res.ok) return null;
    const arrived: ArrivedMessage[] = await res.json();
    return arrived.map(({ conversationId, message }) => ({ conversationId, message: messageOf(message) }));
  } catch {
    return null;
  }
}

/** Remembers that a page has shown an app message. False when that did not work, so the page can try again. */
export async function markRead(runId: string): Promise<boolean> {
  try {
    return (await change("POST", `/api/messages/${runId}/read`)).ok;
  } catch {
    return false;
  }
}

/** A backend from before CDL-47 sends neither time nor mark. */
function messageOf(message: SavedMessage): SavedMessage {
  const { runId, request, reply, status, stopReason, route, sources, workers, card, canContinue, sentAt, unread } = message;
  return {
    runId,
    request,
    reply,
    status,
    stopReason,
    route: routeOf(route),
    sources: sourcesOf(sources),
    workers: workersOf(workers),
    card: cardOf(card),
    canContinue: canContinue ?? false,
    sentAt: sentAt ?? null,
    unread: unread ?? false,
  };
}

function routeOf(route: Route | null): Route | null {
  return route && { selectedPattern: route.selectedPattern, workflow: route.workflow ?? null, reason: route.reason };
}

/** A backend from before CDL-23 sends no workers. */
function workersOf(workers: Worker[] | undefined): Worker[] {
  return (workers ?? []).map(({ name, status, reason, read, findings, seconds }) => ({
    name,
    status,
    reason,
    read,
    findings,
    seconds,
  }));
}

/** A backend from before CDL-55 sends no card, one from before CDL-29 no events, and one from before CDL-58 no replaced card. */
function cardOf(card: Card | null | undefined): Card | null {
  if (!card) return null;
  const { id, kind, state, recipient, recipientName, subject, text, answers, warning, events, fromBrief, replaces, expiresAt, decidedAt } = card;
  return {
    id,
    kind,
    state,
    recipient,
    recipientName,
    subject,
    text,
    answers,
    warning,
    events: events ?? [],
    fromBrief: fromBrief ?? false,
    replaces: replaces ?? null,
    expiresAt,
    decidedAt,
  };
}

/** A backend from before CDL-18 sends no sources. */
function sourcesOf(sources: Source[] | undefined): Source[] {
  return (sources ?? []).map(({ position, type, line }) => ({ position, type, line }));
}

/** Reads one source of a reply again. The backend checks that the run belongs to the user. */
export async function openSource(runId: string, position: number): Promise<SourceResult> {
  try {
    const res = await callWithSession(`/api/runs/${runId}/evidence/${position}`, {}, SOURCE_TIMEOUT_MS);
    if (res.status === 401) return { problem: "SIGNED_OUT" };
    if (res.status === 404) return { problem: "NOT_FOUND" };
    if (!res.ok) return { problem: "FAILED" };
    const { type, startsAt, endsAt, allDay, text, textState, gmailUrl }: OpenedSource = await res.json();
    return { source: { type, startsAt, endsAt, allDay, text, textState, gmailUrl } };
  } catch {
    return { problem: "FAILED" };
  }
}

/** Starts a run and waits until it has ended. Without {@link conversationId} it starts a new conversation. */
export async function startRun(request: string, conversationId: string | null): Promise<SendResult> {
  return waitForRun("/api/runs", JSON.stringify({ request, conversationId }));
}

/** Lets an interrupted run go on and waits until it has ended. */
export async function resumeRun(runId: string): Promise<SendResult> {
  return waitForRun(`/api/runs/${runId}/resume`);
}

/** Sends the email of a card with exactly this text. {@code subject} is null for a reply, whose subject cannot be changed. */
export async function approveEmail(id: string, text: string, subject: string | null): Promise<CardResult> {
  return decide(`/api/approvals/${id}/approve`, JSON.stringify(subject === null ? { text } : { text, subject }));
}

/** Creates exactly these events of a card. */
export async function approveEvents(id: string, events: EventInput[]): Promise<CardResult> {
  return decide(`/api/approvals/${id}/approve`, JSON.stringify({ events }));
}

/** Looks for problems and overlaps of changed events. Null when the app could not find out. */
export async function checkEvents(id: string, events: EventInput[]): Promise<EventCheck[] | null> {
  const connection = await getConnection();
  if (!connection?.signedIn) return null;
  try {
    const init = post(connection.csrf, JSON.stringify({ events }));
    const res = await callWithSession(`/api/approvals/${id}/check`, init, SOURCE_TIMEOUT_MS);
    if (!res.ok) return null;
    const body: { events: EventCheck[] } = await res.json();
    return body.events.map(({ position, problem, checked, overlaps }) => ({ position, problem, checked, overlaps }));
  } catch {
    return null;
  }
}

export async function denyCard(id: string): Promise<CardResult> {
  return decide(`/api/approvals/${id}/deny`);
}

async function decide(path: string, body?: string): Promise<CardResult> {
  const connection = await getConnection();
  if (!connection) return { problem: "UNREACHABLE" };
  if (!connection.signedIn) return { problem: "SIGNED_OUT" };
  try {
    const res = await callWithSession(path, post(connection.csrf, body), APPROVAL_TIMEOUT_MS);
    if (res.ok) {
      const card = cardOf(await res.json());
      return card ? { card } : { problem: "NO_REPLY" };
    }
    // The email may have been sent, or an event created, before the error
    if (res.status >= 500) return { problem: "NO_REPLY" };
    const error: { code?: string; problems?: EventProblem[] } | null = await res.json().catch(() => null);
    if (error?.code === "INVALID_EVENTS") return { problem: "INVALID_EVENTS", events: error.problems ?? [] };
    return { problem: cardProblemFrom(res.status, error?.code) };
  } catch {
    return { problem: "NO_REPLY" };
  }
}

function post(csrf: { header: string; token: string }, body: string | undefined): RequestInit {
  return {
    method: "POST",
    headers: {
      ...(body !== undefined && { "Content-Type": "application/json" }),
      [csrf.header]: csrf.token,
    },
    body,
  };
}

async function waitForRun(path: string, body?: string): Promise<SendResult> {
  const connection = await getConnection();
  if (!connection) return { problem: "UNREACHABLE" };
  if (!connection.signedIn) return { problem: "SIGNED_OUT" };
  try {
    const res = await callWithSession(path, post(connection.csrf, body), RUN_TIMEOUT_MS);
    // Another tab lets the same run go on, or the backend is being stopped
    if (res.status === 409 || res.status === 503) return { problem: "NO_REPLY" };
    if (!res.ok) {
      const error: { code?: string } | null = await res.json().catch(() => null);
      return { problem: problemFrom(res.status, error?.code) };
    }
    const run: RunReply = await res.json();
    return {
      run: {
        id: run.id,
        conversationId: run.conversationId,
        status: run.status,
        stopReason: run.stopReason,
        reply: run.reply ?? "",
        route: routeOf(run.route),
        sources: sourcesOf(run.sources),
        workers: workersOf(run.workers),
        card: cardOf(run.card),
      },
    };
  } catch {
    // The request was sent, so the run may have been handled
    return { problem: "NO_REPLY" };
  }
}
