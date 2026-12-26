"use client";

import { type FormEvent, type KeyboardEvent, useEffect, useReducer, useRef } from "react";
import { sendRequestAction } from "@/app/actions";
import {
  charactersOver,
  isAsked,
  isSendable,
  MAX_REQUEST_LENGTH,
  type Message,
  openConversation,
  PROBLEMS,
  reduce,
  type SavedConversation,
  type SendResult,
  type Tone,
} from "@/lib/conversation";

const LABEL_COLORS: Record<Tone, string> = {
  normal: "bg-emerald-600/15 text-emerald-800 dark:text-emerald-300",
  question: "bg-sky-600/15 text-sky-800 dark:text-sky-300",
  notice: "bg-amber-500/20 text-amber-900 dark:text-amber-200",
  error: "bg-red-600/15 text-red-800 dark:text-red-300",
};

/** Starts with the latest conversation. The backend keeps it; this page only shows it. */
export function Chat({ signInUrl, latest }: { signInUrl: string; latest: SavedConversation | null }) {
  const [state, dispatch] = useReducer(reduce, latest, openConversation);
  const box = useRef<HTMLTextAreaElement>(null);
  const end = useRef<HTMLDivElement>(null);
  const over = charactersOver(state.draft);
  const asked = isAsked(state);

  useEffect(() => {
    end.current?.scrollIntoView({ block: "end" });
  }, [state.messages, state.sending]);

  async function send() {
    if (!isSendable(state)) return;
    dispatch({ type: "send" });
    box.current?.focus();
    let result: SendResult;
    try {
      result = await sendRequestAction(state.draft, state.conversationId);
    } catch {
      result = { problem: "NO_REPLY" };
    }
    dispatch("run" in result ? { type: "reply", run: result.run } : { type: "problem", code: result.problem });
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
      <div className="flex-1 overflow-y-auto py-6">
        {state.messages.length === 0 && !state.sending && (
          <p className="text-sm opacity-70">
            Ask about your meetings and emails, for example “What is my latest email?”. Then you can ask on, for example
            “Who sent it?”.
          </p>
        )}
        <ol role="log" aria-label="Conversation" className="flex flex-col gap-5">
          {state.messages.map((message, index) => (
            <li key={index} className={message.kind === "user" ? "self-end" : "self-start"}>
              <MessageView message={message} />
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
  return (
    <div className="flex max-w-xl flex-col items-start gap-1.5">
      <span className={`rounded-full px-2.5 py-0.5 text-xs font-medium ${LABEL_COLORS[message.tone]}`}>
        {message.label}
      </span>
      <p className="whitespace-pre-wrap wrap-anywhere">{message.text}</p>
      {message.path && (
        <p className="text-xs opacity-70 wrap-anywhere">
          Path: {message.path}. Why: {message.reason}
        </p>
      )}
    </div>
  );
}
