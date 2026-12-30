import Link from "next/link";
import { disconnectAction, signOutAction } from "@/app/actions";
import { type Access, getConnection, SIGN_IN_URL } from "@/lib/api";

const ERRORS: Record<string, string> = {
  access_denied: "You declined access, so nothing was connected.",
  account_mismatch:
    "Another Google account is already connected. Sign in with that account and disconnect it first.",
  sign_in_failed: "Google sign-in did not work. Please try again.",
  backend_failed: "The backend did not answer, so nothing was changed. Please try again.",
};

const NOTICES: Record<string, string> = {
  disconnected: "Google is disconnected and the stored keys are deleted.",
  revoke_yourself:
    "The stored keys are deleted, but Google did not confirm. Please also remove this app at myaccount.google.com/connections.",
  signed_out_first: "Your session had already ended. Sign in again to disconnect Google.",
};

const button =
  "rounded-lg border border-current/20 px-4 py-2 text-sm font-medium hover:bg-current/5";

type Props = {
  searchParams: Promise<{ [key: string]: string | string[] | undefined }>;
};

export async function ConnectionCard({ searchParams }: Props) {
  const { error, notice } = await searchParams;
  const connection = await getConnection();

  return (
    <section className="flex w-full max-w-md flex-col gap-4 rounded-xl border border-current/15 p-6 text-left">
      <h2 className="font-semibold">Google account</h2>
      {typeof error === "string" && (
        <p role="alert" className="text-sm text-red-600 dark:text-red-400">
          {ERRORS[error] ?? ERRORS.sign_in_failed}
        </p>
      )}
      {typeof notice === "string" && NOTICES[notice] && (
        <p role="status" className="text-sm">
          {NOTICES[notice]}
        </p>
      )}
      {connection === null ? (
        <p className="text-sm opacity-70">Start the backend to see your connection.</p>
      ) : connection.signedIn ? (
        <>
          <p className="text-sm">
            Connected as <strong>{connection.email}</strong>
          </p>
          <ul className="text-sm">
            <AccessLine name="Gmail" what="read access" access={connection.gmail} />
            <AccessLine name="Sending email" what="only after you approve it" access={connection.sending} />
            <AccessLine name="Calendar" what="read access" access={connection.calendar} />
            <AccessLine name="Creating events" what="only after you approve them" access={connection.creating} />
          </ul>
          {connection.status === "REAUTH_REQUIRED" && (
            <p role="alert" className="text-sm text-red-600 dark:text-red-400">
              Google access has expired or was cancelled. Sign in again.
            </p>
          )}
          <div className="flex flex-wrap gap-2">
            <Link href="/chat" className={button}>
              Open chat
            </Link>
            {(connection.status === "REAUTH_REQUIRED" ||
              connection.gmail === "MISSING" ||
              connection.sending === "MISSING" ||
              connection.calendar === "MISSING" ||
              connection.creating === "MISSING") && (
              <a href={SIGN_IN_URL} className={button}>
                Sign in again
              </a>
            )}
            <form action={signOutAction}>
              <button className={button}>Sign out</button>
            </form>
            <form action={disconnectAction}>
              <button className={button}>Disconnect Google</button>
            </form>
          </div>
          <p className="text-xs opacity-60">
            Sign out keeps the connection. Disconnect deletes the stored keys and signs out every browser.
          </p>
        </>
      ) : (
        <>
          <p className="text-sm opacity-70">
            The app reads Gmail and Calendar. It sends an email or creates an event only after you approve exactly
            that, and it never deletes anything.
          </p>
          <a href={SIGN_IN_URL} className={`${button} text-center`}>
            Sign in with Google
          </a>
        </>
      )}
    </section>
  );
}

function AccessLine({ name, what, access }: { name: string; what: string; access: Access }) {
  return (
    <li>
      {name}: {access === "GRANTED" ? `✔ allowed, ${what}` : "✖ missing, sign in again to allow it"}
    </li>
  );
}
