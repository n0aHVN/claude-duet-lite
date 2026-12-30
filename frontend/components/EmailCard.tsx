"use client";

import { useEffect, useId, useState } from "react";
import { approveEmailAction, denyCardAction } from "@/app/actions";
import {
  type Card,
  CARD_PROBLEMS,
  type CardProblem,
  type CardResult,
  emailCharactersOver,
  isSendableSubject,
  isSendableText,
  MAX_EMAIL_LENGTH,
  MAX_SUBJECT_LENGTH,
  millisecondsLeft,
} from "@/lib/card";

const TIME = new Intl.DateTimeFormat(undefined, { timeStyle: "short" });

/**
 * An email that waits for the user, or what was decided. Sends exactly the content in the boxes. What came from an email or a
 * model is shown as text only.
 */
export function EmailCard({
  card,
  signInUrl,
  onChange,
}: {
  card: Card;
  signInUrl: string;
  onChange: (card: Card) => void;
}) {
  const [text, setText] = useState(card.text ?? "");
  const [subject, setSubject] = useState(card.subject ?? "");
  const [busy, setBusy] = useState<"approve" | "deny" | null>(null);
  const [problem, setProblem] = useState<CardProblem | null>(null);
  const id = useId();
  const open = card.state === "WAITING";
  const isNew = card.kind === "NEW_EMAIL";
  const over = emailCharactersOver(text);

  useEffect(() => {
    // While the app sends, only its answer says what became of the email
    if (!open || busy !== null) return;
    const timer = setTimeout(() => onChange({ ...card, state: "EXPIRED" }), millisecondsLeft(card, Date.now()));
    return () => clearTimeout(timer);
  }, [open, busy, card, onChange]);

  async function decide(button: "approve" | "deny") {
    setBusy(button);
    setProblem(null);
    let result: CardResult;
    try {
      result = await (button === "approve" ? approveEmailAction(card.id, text, isNew ? subject : null) : denyCardAction(card.id));
    } catch {
      result = { problem: "NO_REPLY" };
    }
    setBusy(null);
    if ("card" in result) onChange(result.card);
    else if (result.problem === "NO_REPLY") onChange({ ...card, state: "SENDING" });
    else setProblem(result.problem === "INVALID_EVENTS" ? "FAILED" : result.problem);
  }

  if (card.recipient === null) return null;
  return (
    <section
      aria-label={isNew ? "New email" : "Reply"}
      className="flex w-full flex-col gap-2 rounded-xl border border-current/25 p-4 text-sm"
    >
      {open && isNew && <p>A new email will be sent to this address with this content.</p>}
      <p className="wrap-anywhere">
        <span className="opacity-70">To: </span>
        <strong>{card.recipient}</strong>
        {card.recipientName && ` (${card.recipientName})`}
      </p>
      {open && isNew ? (
        <label className="flex flex-col gap-1">
          <span className="opacity-70">Subject</span>
          <input
            type="text"
            value={subject}
            maxLength={MAX_SUBJECT_LENGTH}
            aria-invalid={!isSendableSubject(subject)}
            disabled={busy !== null}
            onChange={(event) => setSubject(event.target.value)}
            className="w-full rounded-lg border border-current/25 bg-transparent p-2"
          />
        </label>
      ) : (
        <p className="wrap-anywhere">
          <span className="opacity-70">Subject: </span>
          {card.subject}
        </p>
      )}
      {card.answers && (
        <p className="opacity-70 wrap-anywhere">Answers: {card.answers}</p>
      )}
      {open && card.warning === "NO_REPLY_ADDRESS" && (
        <p className="text-amber-900 dark:text-amber-200">Nobody may read an answer to this address.</p>
      )}
      {open ? (
        <>
          <textarea
            aria-label="Text of the email"
            aria-describedby={id}
            aria-invalid={over > 0}
            rows={4}
            value={text}
            disabled={busy !== null}
            onChange={(event) => setText(event.target.value)}
            className="max-h-96 w-full resize-y rounded-lg border border-current/25 bg-transparent p-2 field-sizing-content"
          />
          <p id={id} className={over > 0 ? "text-xs text-red-700 dark:text-red-400" : "text-xs opacity-70"}>
            {text.length} of {MAX_EMAIL_LENGTH} characters. You can change the {isNew ? "subject and text" : "text"}. Valid until{" "}
            <time dateTime={card.expiresAt} suppressHydrationWarning>
              {TIME.format(new Date(card.expiresAt))}
            </time>
            .
          </p>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              disabled={busy !== null || !isSendableText(text) || (isNew && !isSendableSubject(subject))}
              onClick={() => void decide("approve")}
              className="rounded-lg bg-foreground px-4 py-2 font-medium text-background disabled:opacity-40"
            >
              {busy === "approve" ? "Sending…" : "Approve and send"}
            </button>
            <button
              type="button"
              disabled={busy !== null}
              onClick={() => void decide("deny")}
              className="rounded-lg border border-current/25 px-4 py-2 font-medium disabled:opacity-40"
            >
              Deny
            </button>
          </div>
          {problem && (
            <p role="alert" className="text-red-700 dark:text-red-400">
              {CARD_PROBLEMS[problem]}{" "}
              {problem === "SIGNED_OUT" && (
                <a href={signInUrl} target="_blank" rel="noopener" className="underline underline-offset-4">
                  Sign in with Google
                </a>
              )}
            </p>
          )}
        </>
      ) : (
        <p className="whitespace-pre-wrap wrap-anywhere">{card.text}</p>
      )}
    </section>
  );
}
