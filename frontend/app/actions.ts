"use server";

import { cookies } from "next/headers";
import { redirect } from "next/navigation";
import { disconnectGoogle, SESSION_COOKIE, signOut } from "@/lib/api";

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
