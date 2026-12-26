"use server";

import { cookies } from "next/headers";
import { redirect } from "next/navigation";
import { disconnectGoogle, SESSION_COOKIE, signOut, startRun } from "@/lib/api";
import { isAllowed, type SendResult } from "@/lib/conversation";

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
