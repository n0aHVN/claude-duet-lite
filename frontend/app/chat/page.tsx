import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";
import { Chat } from "@/components/Chat";
import { getConnection, getLatestConversation, SIGN_IN_URL } from "@/lib/api";

export const metadata: Metadata = { title: "Chat · Claude Duet Lite" };

export default function ChatPage() {
  return (
    <main className="mx-auto flex h-dvh w-full max-w-3xl flex-col px-4">
      <header className="flex items-center justify-between border-b border-current/15 py-3">
        <h1 className="font-semibold">Claude Duet Lite</h1>
        <Link href="/" className="text-sm underline underline-offset-4">
          Google account
        </Link>
      </header>
      <Suspense fallback={<p className="py-8 text-sm opacity-70">Checking your sign-in…</p>}>
        <ChatOrSignIn />
      </Suspense>
    </main>
  );
}

async function ChatOrSignIn() {
  const connection = await getConnection();
  if (connection === null) return <NoAnswer />;
  if (!connection.signedIn) {
    return (
      <div className="flex flex-col items-start gap-4 py-8">
        <p className="text-sm">Sign in to send a request.</p>
        <a
          href={SIGN_IN_URL}
          className="rounded-lg border border-current/20 px-4 py-2 text-sm font-medium hover:bg-current/5"
        >
          Sign in with Google
        </a>
      </div>
    );
  }
  const latest = await getLatestConversation();
  if (latest === "FAILED") return <NoAnswer />;
  return <Chat signInUrl={SIGN_IN_URL} latest={latest} />;
}

function NoAnswer() {
  return (
    <p role="alert" className="py-8 text-sm">
      The backend or its database does not answer. Start both, then reload this page.
    </p>
  );
}
