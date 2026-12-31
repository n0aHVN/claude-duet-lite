"use server";

import { cookies } from "next/headers";
import { redirect } from "next/navigation";
import {
  approveEmail,
  approveEvents,
  checkEvents,
  denyCard,
  disconnectGoogle,
  getLatestConversation,
  markRead,
  openSource,
  resumeRun,
  SESSION_COOKIE,
  signOut,
  startRun,
} from "@/lib/api";
import { type CardResult, isSendableSubject, isSendableText } from "@/lib/card";
import { isAllowed, type SavedConversation, type SendResult } from "@/lib/conversation";
import { type EventCheck, eventInputs } from "@/lib/events";
import type { SourceResult } from "@/lib/source";

export async function signOutAction() {
  let target = "/";
  try {
    await signOut();
    (await cookies()).delete(SESSION_COOKIE);
  } catch {
    target = "/?error=backend_failed";
  }
  redirect(target);
}

const DISCONNECT_NOTICES = {
  REVOKED: "/?notice=disconnected",
  NOT_CONFIRMED: "/?notice=revoke_yourself",
  SIGNED_OUT: "/?notice=signed_out_first",
};

export async function disconnectAction() {
  let target = "/?error=backend_failed";
  try {
    target = DISCONNECT_NOTICES[await disconnectGoogle()];
    (await cookies()).delete(SESSION_COOKIE);
  } catch {
    // keep the error target
  }
  redirect(target);
}

const UUID = /^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i;

/** Can be called without the page, so it checks its input again. The backend checks the session and the rest. */
export async function sendRequestAction(request: unknown, conversationId: unknown): Promise<SendResult> {
  if (typeof request !== "string" || !isAllowed(request)) return { problem: "NOT_ACCEPTED" };
  if (conversationId === null) return startRun(request.trim(), null);
  if (typeof conversationId !== "string" || !UUID.test(conversationId)) return { problem: "CONVERSATION_CLOSED" };
  return startRun(request.trim(), conversationId);
}

/** Can be called without the page, so it checks its input again. The backend checks that the run belongs to the user. */
export async function resumeAction(runId: unknown): Promise<SendResult> {
  if (typeof runId !== "string" || !UUID.test(runId)) return { problem: "BACKEND_FAILED" };
  return resumeRun(runId);
}

/** Can be called without the page, so it checks its input again. The backend checks that the card belongs to the user. */
export async function approveEmailAction(id: unknown, text: unknown, subject: unknown): Promise<CardResult> {
  if (typeof id !== "string" || !UUID.test(id)) return { problem: "NOT_FOUND" };
  if (typeof text !== "string" || !isSendableText(text)) return { problem: "INVALID_TEXT" };
  if (subject !== null && (typeof subject !== "string" || !isSendableSubject(subject))) return { problem: "INVALID_SUBJECT" };
  return approveEmail(id, text, subject);
}

/** Can be called without the page, so it checks its input again. The backend checks every value of the events. */
export async function approveEventsAction(id: unknown, events: unknown): Promise<CardResult> {
  if (typeof id !== "string" || !UUID.test(id)) return { problem: "NOT_FOUND" };
  const inputs = eventInputs(events);
  if (inputs === null) return { problem: "INVALID_EVENTS", events: [{ position: null, code: "NOTHING_TICKED" }] };
  return approveEvents(id, inputs);
}

/** Changes nothing. Null when the app could not find out. */
export async function checkEventsAction(id: unknown, events: unknown): Promise<EventCheck[] | null> {
  const inputs = eventInputs(events);
  return typeof id === "string" && UUID.test(id) && inputs !== null ? checkEvents(id, inputs) : null;
}

export async function denyCardAction(id: unknown): Promise<CardResult> {
  if (typeof id !== "string" || !UUID.test(id)) return { problem: "NOT_FOUND" };
  return denyCard(id);
}

export async function latestConversationAction(): Promise<SavedConversation | null | "FAILED"> {
  return getLatestConversation();
}

/** Can be called without the page, so it checks its input again. The backend checks that the message belongs to the user. */
export async function markReadAction(runId: unknown): Promise<boolean> {
  return typeof runId === "string" && UUID.test(runId) && markRead(runId);
}

/** Can be called without the page, so it checks its input again. */
export async function openSourceAction(runId: unknown, position: unknown): Promise<SourceResult> {
  if (typeof runId !== "string" || !UUID.test(runId) || !Number.isInteger(position)) return { problem: "NOT_FOUND" };
  return openSource(runId, position as number);
}
