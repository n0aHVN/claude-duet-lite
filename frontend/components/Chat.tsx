"use client";

import { type FormEvent, type KeyboardEvent, useCallback, useEffect, useReducer, useRef, useSyncExternalStore } from "react";
import { latestConversationAction, markReadAction, resumeAction, sendRequestAction } from "@/app/actions";
import { EmailCard } from "@/components/EmailCard";
import { EventsCard } from "@/components/EventsCard";
import { Sources } from "@/components/Sources";
import type { Card } from "@/lib/card";
import {
  type ArrivedMessage,
  charactersOver,
  isAsked,
  isSendable,
  isWaiting,
  MAX_REQUEST_LENGTH,
  type Message,
  newMessages,
  openConversation,
  PROBLEMS,
  reduce,
  type SavedConversation,
  type SendResult,
  sentText,
  type Tone,
} from "@/lib/conversation";

const LABEL_COLORS: Record<Tone, string> = {
  normal: "bg-emerald-600/15 text-emerald-800 dark:text-emerald-300",
  question: "bg-sky-600/15 text-sky-800 dark:text-sky-300",
  notice: "bg-amber-500/20 text-amber-900 dark:text-amber-200",
  error: "bg-red-600/15 text-red-800 dark:text-red-300",
};

/** How long the page waits before it asks again what became of a message. */
const CHECK_MS = 3000;

/** How long the page waits before it asks again for messages that the app wrote itself. */
const NEWS_MS = 5000;

/** So close to the end, the page scrolls on to a new message. */
const AT_END_PX = 60;

function onVisibilityChange(changed: () => void) {
  document.addEventListener("visibilitychange", changed);
  return () => document.removeEventListener("visibilitychange", changed);
}

/** Null when the app did not answer. */
async function askForNews(): Promise<ArrivedMessage[] | null> {
  try {
    const res = await fetch("/chat/messages", { cache: "no-store" });
    return res.ok ? await res.json() : null;
  } catch {
    return null;
  }
}

/** Starts with the latest conversation. The backend keeps it; this page only shows it. */
export function Chat({ signInUrl, latest }: { signInUrl: string; latest: SavedConversation | null }) {
  const [state, dispatch] = useReducer(reduce, latest, openConversation);
  const box = useRef<HTMLTextAreaElement>(null);
  const end = useRef<HTMLDivElement>(null);
  /** False while the user has scrolled up to read something. */
  const follows = useRef(true);
  const marked = useRef(new Set<string>());
  const visible = useSyncExternalStore(
    onVisibilityChange,
    () => document.visibilityState === "visible",
    () => false,
  );
  const over = charactersOver(state.draft);
  const asked = isAsked(state);
  const waiting = isWaiting(state);
  const changeCard = useCallback((card: Card) => dispatch({ type: "card", card }), []);

  useEffect(() => {
    if (follows.current) end.current?.scrollIntoView({ block: "end" });
  }, [state.messages, state.sending]);

  useEffect(() => {
    if (!visible) return;
    let timer: ReturnType<typeof setTimeout>;
    let left = false;
    async function ask() {
      const messages = await askForNews();
      if (left) return;
      if (messages) dispatch({ type: "arrived", messages });
      timer = setTimeout(ask, NEWS_MS);
    }
    void ask();
    return () => {
      left = true;
      clearTimeout(timer);
    };
  }, [visible]);

  useEffect(() => {
    if (!visible) return;
    for (const runId of newMessages(state)) {
      if (marked.current.has(runId)) continue;
      marked.current.add(runId);
      markReadAction(runId)
        .catch(() => false)
        .then((done) => {
          // The next change of the page tries again
          if (!done) marked.current.delete(runId);
        });
    }
  }, [visible, state]);

  useEffect(() => {
    if (!waiting) return;
    let timer: ReturnType<typeof setTimeout>;
    let left = false;
    async function check() {
      const saved = await latestConversationAction().catch(() => "FAILED" as const);
      if (left) return;
      // While the backend is off it cannot say what became of the message
      if (saved !== "FAILED") dispatch({ type: "loaded", saved });
      timer = setTimeout(check, CHECK_MS);
    }
    timer = setTimeout(check, CHECK_MS);
    return () => {
      left = true;
      clearTimeout(timer);
    };
  }, [waiting]);

  async function send() {
    if (!isSendable(state)) return;
    follows.current = true;
    dispatch({ type: "send" });
    box.current?.focus();
    await receive(sendRequestAction(state.draft, state.conversationId));
  }

  async function resume(runId: string) {
    dispatch({ type: "resume", runId });
    box.current?.focus();
    await receive(resumeAction(runId));
  }

  async function receive(answer: Promise<SendResult>) {
    let result: SendResult;
    try {
      result = await answer;
    } catch {
      result = { problem: "NO_REPLY" };
    }
    follows.current = true;
    dispatch("run" in result ? { type: "reply", run: result.run } : { type: "problem", code: result.problem });
  }

  async function openLast() {
    const saved = await latestConversationAction().catch(() => "FAILED" as const);
    if (saved === "FAILED") return;
    follows.current = true;
    dispatch({ type: "open", saved });
  }

  function onSubmit(event: FormEvent) {
    event.preventDefault();
    void send();
  }

  function onKeyDown(event: KeyboardEvent) {
    // While a character is being composed, for example in Vietnamese, Enter belongs to the input method
    if (event.key === "Enter" && !event.shiftKey && !event.nativeEvent.isComposing) {
      event.preventDefault();
      void send();
    }
  }

  return (
    <>
      <div className="flex justify-end pt-3">
        <button
          type="button"
          disabled={state.sending || state.messages.length === 0}
          onClick={() => {
            dispatch({ type: "new" });
            box.current?.focus();
          }}
          className="text-sm underline underline-offset-4 disabled:opacity-40"
        >
          New conversation
        </button>
      </div>
      {state.elsewhere && (
        <p role="status" className="pt-3 text-sm">
          There is a new message in your last conversation.{" "}
          <button
            type="button"
            disabled={state.sending}
            onClick={() => void openLast()}
            className="underline underline-offset-4 disabled:opacity-40"
          >
            Open it
          </button>
        </p>
      )}
      <div
        onScroll={({ currentTarget: list }) => {
          follows.current = list.scrollHeight - list.scrollTop - list.clientHeight < AT_END_PX;
        }}
        className="flex-1 overflow-y-auto py-6"
      >
        {state.messages.length === 0 && !state.sending && (
          <p className="text-sm opacity-70">
            Ask about your meetings and emails, for example “What is my latest email?”. Then you can ask on, for example
            “Who sent it?”.
          </p>
        )}
        <ol role="log" aria-label="Conversation" className="flex flex-col gap-5">
          {state.messages.map((message, index) => (
            <li key={message.kind === "reply" ? message.runId : index} className={message.kind === "user" ? "self-end" : "self-start"}>
              {message.kind === "interrupted" ? (
                <Interrupted
                  text={message.text}
                  disabled={state.sending}
                  working={state.resuming === message.runId}
                  onContinue={() => void resume(message.runId)}
                />
              ) : (
                <MessageView message={message} />
              )}
              {message.kind === "reply" && message.card && (
                <div className="mt-3 max-w-xl">
                  {message.card.kind === "EVENTS" ? (
                    <EventsCard
                      key={message.card.id}
                      card={message.card}
                      runId={message.runId}
                      signInUrl={signInUrl}
                      onChange={changeCard}
                    />
                  ) : (
                    <EmailCard key={message.card.id} card={message.card} signInUrl={signInUrl} onChange={changeCard} />
                  )}
                </div>
              )}
            </li>
          ))}
        </ol>
        <p role="status" className="mt-5 text-sm opacity-70">
          {state.sending && "Working on it… This can take a minute or two."}
        </p>
        <div ref={end} />
      </div>

      <form onSubmit={onSubmit} className="flex flex-col gap-2 pb-4">
        {state.problem && (
          <p role="alert" className="text-sm text-red-700 dark:text-red-400">
            {PROBLEMS[state.problem]}{" "}
            {state.problem === "SIGNED_OUT" && (
              <a href={signInUrl} target="_blank" rel="noopener" className="underline underline-offset-4">
                Sign in with Google
              </a>
            )}
          </p>
        )}
        {asked && (
          <p id="question-hint" className="text-sm">
            Answer the question above, or ask something else.
          </p>
        )}
        <div className="flex items-end gap-2 rounded-xl border border-current/25 p-2 focus-within:border-current/60">
          <textarea
            ref={box}
            aria-label="Your request"
            aria-describedby="question-hint length-hint"
            aria-invalid={over > 0}
            placeholder={asked ? "Your answer…" : "Ask anything…"}
            rows={2}
            value={state.draft}
            onChange={(event) => dispatch({ type: "write", draft: event.target.value })}
            onKeyDown={onKeyDown}
            className="max-h-48 flex-1 resize-none bg-transparent p-1 outline-none field-sizing-content"
          />
          <button
            type="submit"
            disabled={!isSendable(state)}
            className="rounded-lg bg-foreground px-4 py-2 text-sm font-medium text-background disabled:opacity-40"
          >
            Send
          </button>
        </div>
        <p id="length-hint" role="status" className="text-xs text-red-700 dark:text-red-400">
          {over > 0 && `Too long by ${over}. The limit is ${MAX_REQUEST_LENGTH} characters.`}
        </p>
      </form>
    </>
  );
}

/** Nothing goes on by itself: the user decides. */
function Interrupted({
  text,
  disabled,
  working,
  onContinue,
}: {
  text: string;
  disabled: boolean;
  working: boolean;
  onContinue: () => void;
}) {
  return (
    <div className="flex max-w-xl flex-col items-start gap-1.5">
      <span className={`rounded-full px-2.5 py-0.5 text-xs font-medium ${LABEL_COLORS.notice}`}>Interrupted</span>
      <p>{text}</p>
      <button
        type="button"
        disabled={disabled}
        onClick={onContinue}
        className="flex items-center gap-1.5 text-sm underline underline-offset-4 disabled:opacity-40"
      >
        <svg
          aria-hidden="true"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
          className={`size-4 ${working ? "motion-safe:animate-spin" : ""}`}
        >
          <path d="M20 11a8 8 0 1 0-2.3 6.3M20 4v7h-7" />
        </svg>
        Continue
      </button>
    </div>
  );
}

/** Text comes from models and emails, so it is shown as text only: no HTML, Markdown or links. */
function MessageView({ message }: { message: Message }) {
  if (message.kind === "user") {
    return (
      <p className="max-w-xl rounded-2xl bg-current/10 px-4 py-2 whitespace-pre-wrap wrap-anywhere">
        <span className="sr-only">You: </span>
        {message.text}
      </p>
    );
  }
  if (message.kind !== "reply") return <p className="max-w-xl text-sm opacity-70">{message.text}</p>;
  return (
    <div className="flex max-w-xl flex-col items-start gap-1.5">
      <div className="flex flex-wrap items-center gap-2 text-xs">
        <span className={`rounded-full px-2.5 py-0.5 font-medium ${LABEL_COLORS[message.tone]}`}>{message.label}</span>
        {message.app && <span className="opacity-70">{sentText(message.app.sentAt)}</span>}
        {message.app?.isNew && <span className="font-semibold">New</span>}
      </div>
      <p className="whitespace-pre-wrap wrap-anywhere">{message.text}</p>
      <Sources runId={message.runId} sources={message.sources} />
      {message.path && (
        <p className="text-xs opacity-70 wrap-anywhere">
          Path: {message.path}. Why: {message.reason}
        </p>
      )}
      {message.helpers.map((line) => (
        <p key={line} className="text-xs opacity-70 wrap-anywhere">
          {line}
        </p>
      ))}
    </div>
  );
}
