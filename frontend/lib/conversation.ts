/** The rules of the chat page. Node tests them directly, so the only import names its file. */

import { type Card, cardEnd } from "./card.ts";

/** Same limit as the backend, which also counts UTF-16 units. */
export const MAX_REQUEST_LENGTH = 2000;

export type Route = { selectedPattern: string; workflow: string | null; reason: string };

/** An email or event below a reply. The backend writes the line. */
export type Source = { position: number; type: string; line: string };

/** What one helper of a review did, counted by the backend. {@code read} are emails or events. */
export type Worker = {
  name: string;
  status: string;
  reason: string | null;
  read: number;
  findings: number;
  seconds: number;
};

/** The part of the backend's answer that the page shows. */
export type RunReply = {
  /** The run, which is needed to open one of its sources. */
  id: string;
  conversationId: string;
  status: string;
  stopReason: string | null;
  reply: string;
  /** Null when the model failed before a path was selected. */
  route: Route | null;
  sources: Source[];
  /** Empty except for a review. */
  workers: Worker[];
  /** An email or events that wait for the user, or null. */
  card: Card | null;
};

/** A message of a loaded conversation. Without a reply, {@code reply} and {@code status} are null. */
export type SavedMessage = {
  runId: string;
  /** Null for a message that the app wrote itself. */
  request: string | null;
  reply: string | null;
  status: string | null;
  stopReason: string | null;
  route: Route | null;
  sources: Source[];
  workers: Worker[];
  card: Card | null;
  /** The app was stopped while it worked on this message, and the user can let it go on. */
  canContinue: boolean;
  sentAt: string | null;
  /** An app message that no page has shown yet. */
  unread: boolean;
};

/** The latest conversation of the user, oldest message first. */
export type SavedConversation = { id: string; messages: SavedMessage[] };

/** An app message that came while the page was open. */
export type ArrivedMessage = { conversationId: string; message: SavedMessage };

/** Why there is no reply. */
export const PROBLEMS = {
  UNREACHABLE: "The backend or its database does not answer, so nothing was sent. Check that both are running, then send again.",
  SIGNED_OUT: "You are signed out, so nothing was sent. Sign in in the new tab, then come back and send again.",
  NO_REPLY: "The app did not receive this message. Please send it again.",
  NOT_ACCEPTED: "The app did not accept this text. Change it, then send again.",
  CONVERSATION_CLOSED: "This conversation can no longer be continued. Your next message starts a new one.",
  BACKEND_FAILED: "The app had an error and gave no reply. Please try again.",
} as const;

export type ProblemCode = keyof typeof PROBLEMS;

export type SendResult = { run: RunReply } | { problem: ProblemCode };

export type Tone = "normal" | "question" | "notice" | "error";

export type Message =
  | { kind: "user"; text: string }
  | {
      kind: "reply";
      text: string;
      label: string;
      tone: Tone;
      path: string | null;
      reason: string | null;
      runId: string;
      sources: Source[];
      /** One line for each helper of a review. */
      helpers: string[];
      card: Card | null;
      /** Null for an answer to the user. {@code isNew} stays until the page is loaded again. */
      app: { sentAt: string | null; isNew: boolean } | null;
    }
  /** The app may still be working on the message above. {@code runId} is null until the app says that it has the message. */
  | { kind: "waiting"; text: string; runId: string | null }
  /** The app was stopped while it worked on the message above. */
  | { kind: "interrupted"; text: string; runId: string };

export type Conversation = {
  messages: Message[];
  draft: string;
  /** The conversation that the next message belongs to. Null starts a new one. */
  conversationId: string | null;
  sending: boolean;
  /** The interrupted run that goes on right now. */
  resuming: string | null;
  problem: ProblemCode | null;
  /** The user pressed "New conversation", so nothing is shown here before they send something. */
  left: boolean;
  /** An app message came to the last conversation, which this page does not show. */
  elsewhere: boolean;
};

export type ConversationEvent =
  | { type: "write"; draft: string }
  | { type: "send" }
  | { type: "reply"; run: RunReply }
  | { type: "problem"; code: ProblemCode }
  | { type: "resume"; runId: string }
  /** The user decided about a card, or its time is over. */
  | { type: "card"; card: Card }
  | { type: "loaded"; saved: SavedConversation | null }
  | { type: "arrived"; messages: ArrivedMessage[] }
  /** The user wants to see the last conversation. */
  | { type: "open"; saved: SavedConversation | null }
  | { type: "new" };

export const newConversation: Conversation = {
  messages: [],
  draft: "",
  conversationId: null,
  sending: false,
  resuming: null,
  problem: null,
  left: false,
  elsewhere: false,
};

/** The page after it was loaded. Null when the user has no conversation yet. */
export function openConversation(saved: SavedConversation | null): Conversation {
  if (saved === null) return newConversation;
  const lastRequest = saved.messages.findLastIndex((message) => message.request !== null);
  return {
    ...newConversation,
    conversationId: saved.id,
    messages: saved.messages.flatMap((message, index): Message[] =>
      message.request === null
        ? [appMessage(message)]
        : [{ kind: "user", text: message.request }, savedReply(message, index === lastRequest)],
    ),
  };
}

/** Whether the page has to ask the app what became of a message. */
export function isWaiting(state: Conversation): boolean {
  return (
    !state.sending &&
    state.messages.some(
      (message) => message.kind === "waiting" || (message.kind === "reply" && message.card?.state === "SENDING"),
    )
  );
}

/** Whether the app waits for an answer. The next message may still ask something else. An app message closes no question. */
export function isAsked(state: Conversation): boolean {
  const last = state.messages.findLast((message) => message.kind !== "reply" || message.app === null);
  return !state.sending && last?.kind === "reply" && last.tone === "question";
}

/** The app messages that are marked as new. */
export function newMessages(state: Conversation): string[] {
  return state.messages.flatMap((message) => (message.kind === "reply" && message.app?.isNew ? [message.runId] : []));
}

export function charactersOver(text: string): number {
  return Math.max(0, text.trim().length - MAX_REQUEST_LENGTH);
}

export function isAllowed(text: string): boolean {
  return text.trim() !== "" && charactersOver(text) === 0;
}

export function isSendable(state: Conversation): boolean {
  return !state.sending && isAllowed(state.draft);
}

export function reduce(state: Conversation, event: ConversationEvent): Conversation {
  switch (event.type) {
    case "write":
      return { ...state, draft: event.draft };
    case "send":
      if (!isSendable(state)) return state;
      return {
        ...state,
        messages: [...state.messages, { kind: "user", text: state.draft.trim() }],
        draft: "",
        sending: true,
        problem: null,
      };
    case "reply":
      return {
        ...state,
        messages: afterNewCard(
          state.resuming === null
            ? [...state.messages, replyMessage(event.run)]
            : replaceInterrupted(state, replyMessage(event.run)),
          event.run.card,
        ),
        conversationId: event.run.conversationId,
        sending: false,
        resuming: null,
        left: false,
        elsewhere: false,
      };
    case "resume":
      if (state.sending || !state.messages.some((message) => isInterrupted(message, event.runId))) return state;
      return { ...state, sending: true, resuming: event.runId, problem: null };
    case "card":
      return { ...state, messages: withCard(state.messages, event.card) };
    case "loaded":
      return isWaiting(state) ? afterLoading(state, event.saved) : state;
    case "arrived":
      return afterArrival(state, event.messages);
    case "open":
      return state.sending || event.saved === null ? state : { ...openConversation(event.saved), draft: state.draft };
    case "problem": {
      if (state.resuming !== null) {
        const waiting: Message = { kind: "waiting", text: WAITING, runId: state.resuming };
        return {
          ...state,
          messages: event.code === "NO_REPLY" ? replaceInterrupted(state, waiting) : state.messages,
          sending: false,
          resuming: null,
          problem: event.code === "NO_REPLY" ? null : event.code,
        };
      }
      if (event.code === "NO_REPLY") {
        // It may have reached the app, so it stays in the conversation until the app says what became of it
        return { ...state, messages: [...state.messages, { kind: "waiting", text: WAITING, runId: null }], sending: false };
      }
      // The last message is the one that was not delivered; its text goes back into the box.
      const undelivered = state.messages.at(-1)?.text ?? "";
      return {
        ...state,
        messages: state.messages.slice(0, -1),
        draft: state.draft.trim() === "" ? undelivered : `${undelivered}\n${state.draft}`,
        conversationId: event.code === "CONVERSATION_CLOSED" ? null : state.conversationId,
        sending: false,
        problem: event.code,
      };
    }
    case "new":
      return state.sending ? state : { ...newConversation, draft: state.draft, left: true };
  }
}

const WAITING = "No reply yet. The app may still be working on it, so this page keeps checking.";

function afterArrival(state: Conversation, arrived: ArrivedMessage[]): Conversation {
  if (state.conversationId === null) {
    // The page learns with the reply where its message went, and asks again after that
    if (arrived.length === 0 || state.sending) return state;
    if (state.left || state.messages.length > 0) return state.elsewhere ? state : { ...state, elsewhere: true };
  }
  const conversationId = state.conversationId ?? arrived[0].conversationId;
  const known = new Set(state.messages.flatMap((message) => ("runId" in message ? [message.runId] : [])));
  const added = arrived
    .filter((entry) => entry.conversationId === conversationId && !known.has(entry.message.runId))
    .map((entry) => appMessage(entry.message));
  if (added.length === 0) return state;
  // The message that is on its way stays the last one, so that its reply stands below it
  const end = state.sending && state.resuming === null ? state.messages.length - 1 : state.messages.length;
  return { ...state, conversationId, messages: state.messages.toSpliced(end, 0, ...added) };
}

/** The message above a card says the same as the card. A brief stays, and the result stands below it, as the backend saves it. */
function withCard(messages: Message[], card: Card): Message[] {
  const end = cardEnd(card);
  return messages.map((message) =>
    message.kind === "reply" && message.card?.id === card.id
      ? {
          ...message,
          card,
          ...(end && {
            text: card.fromBrief ? `${message.text}\n\n${end.text}` : end.text,
            ...replyLabel("COMPLETED", end.stopReason),
          }),
        }
      : message,
  );
}

/** A new email takes the place of the older one, the events of a new brief that of the brief before it, and corrected events that of their card. */
function afterNewCard(messages: Message[], added: Card | null): Message[] {
  if (added === null) return messages;
  return messages
    .flatMap((message) => (message.kind === "reply" && message.card ? [message.card] : []))
    .filter((card) => card.id !== added.id && card.state === "WAITING" && standsFor(added, card))
    .reduce((changed, card) => withCard(changed, { ...card, state: "REPLACED" }), messages);
}

function standsFor(added: Card, older: Card): boolean {
  if (added.kind !== "EVENTS") return older.kind !== "EVENTS";
  return (added.fromBrief && older.fromBrief) || added.replaces === older.id;
}

function isInterrupted(message: Message, runId: string | null): boolean {
  return message.kind === "interrupted" && message.runId === runId;
}

/** The answer appears below its own question, also when the user asked something else since. */
function replaceInterrupted(state: Conversation, other: Message): Message[] {
  return state.messages.map((message) => (isInterrupted(message, state.resuming) ? other : message));
}

/** What the app has saved replaces what the page shows, so that every question is shown once. */
function afterLoading(state: Conversation, saved: SavedConversation | null): Conversation {
  const known = new Set(state.messages.flatMap((message) => ("runId" in message && message.runId ? [message.runId] : [])));
  const unsure = state.messages.findIndex((message) => message.kind === "waiting" && message.runId === null);
  const requests = (saved?.messages ?? []).filter((message) => message.request !== null);
  if (unsure >= 0 && requests.every((message) => known.has(message.runId))) {
    // The app never got it
    const text = state.messages[unsure - 1].text;
    return {
      ...state,
      messages: state.messages.filter((_, index) => index !== unsure && index !== unsure - 1),
      draft: state.draft.trim() === "" ? text : `${text}\n${state.draft}`,
      problem: "NO_REPLY",
    };
  }
  // Another tab can have started another conversation
  if (saved === null || (state.conversationId !== null && state.conversationId !== saved.id)) return state;
  const opened = openConversation(saved);
  const marked = new Set(newMessages(state));
  const messages = opened.messages.map((message) =>
    message.kind === "reply" && message.app && marked.has(message.runId)
      ? { ...message, app: { ...message.app, isNew: true } }
      : message,
  );
  return { ...opened, messages, draft: state.draft, problem: state.problem };
}

function savedReply(
  { runId, reply, status, stopReason, route, sources, workers, card, canContinue }: SavedMessage,
  last: boolean,
): Message {
  if (status === null && canContinue) {
    return { kind: "interrupted", text: "The app was stopped before it could answer this.", runId };
  }
  if (status === null && last) return { kind: "waiting", text: WAITING, runId };
  if (status === null) {
    return {
      kind: "reply",
      text: "There is no reply to this message.",
      label: "No reply",
      tone: "notice",
      path: null,
      reason: null,
      runId,
      sources: [],
      helpers: [],
      card: null,
      app: null,
    };
  }
  return replyMessage({ id: runId, status, stopReason, reply: reply ?? "", route, sources, workers, card });
}

/** A message that the app wrote itself. It is saved with its text, so it always has one. */
function appMessage({ runId, reply, status, stopReason, route, sources, workers, card, sentAt, unread }: SavedMessage): Message {
  return {
    ...replyMessage({ id: runId, status: status ?? "", stopReason, reply: reply ?? "", route, sources, workers, card }),
    app: { sentAt, isNew: unread },
  };
}

const SENT = new Intl.DateTimeFormat("en-GB", { day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" });

/** Such as "30 Dec, 09:05". Empty when it is no time. */
export function sentText(sentAt: string | null): string {
  const time = new Date(sentAt ?? NaN);
  return Number.isNaN(time.getTime()) ? "" : SENT.format(time);
}

function replyMessage(run: Omit<RunReply, "conversationId">): Extract<Message, { kind: "reply" }> {
  return {
    kind: "reply",
    text: run.reply,
    ...replyLabel(run.status, run.stopReason),
    path: run.route && pathText(run.route),
    reason: run.route && run.route.reason,
    runId: run.id,
    sources: run.sources,
    helpers: run.workers.map(workerText),
    card: run.card,
    app: null,
  };
}

/** Such as "Email helper: 12 emails read, 4 findings, 9 s". */
export function workerText({ name, status, reason, read, findings, seconds }: Worker): string {
  const email = name === "EMAIL";
  const helper = email ? "Email helper" : "Calendar helper";
  const why = reason === null ? "" : `, ${WORKER_REASONS[reason] ?? "for an unknown reason"}`;
  if (status === "FAILED") return `${helper}: failed${why}`;
  const counted = (count: number, one: string) => `${count} ${one}${count === 1 ? "" : "s"}`;
  const done = `${helper}: ${counted(read, email ? "email" : "event")} read, ${counted(findings, "finding")}, ${seconds} s`;
  return status === "LIMIT_REACHED" ? `${done}, did not finish${why}` : done;
}

const WORKER_REASONS: Record<string, string> = {
  OUT_OF_TIME: "it took too long",
  STEP_LIMIT: "it needed too many steps",
  TOKEN_LIMIT: "there was too much to read",
  COST_LIMIT: "it became too expensive",
  RETRIEVAL_FAILED: "it could not read its source",
  MODEL_FAILED: "the AI model gave no answer",
  INVALID_OUTPUT: "its answer had a wrong form",
  NO_EVIDENCE: "none of its findings could be proven",
};

export function replyLabel(status: string, stopReason: string | null): { label: string; tone: Tone } {
  switch (stopReason) {
    case "CLARIFICATION_ASKED":
    // The agent cannot go on without an answer of the user
    case "HANDED_OVER":
      return { label: "Question", tone: "question" };
    case "STEP_LIMIT":
      return { label: "Stopped: too many steps", tone: "notice" };
    case "TOKEN_LIMIT":
      return { label: "Stopped: too much to read", tone: "notice" };
    case "COST_LIMIT":
      return { label: "Stopped: too expensive", tone: "notice" };
    case "OUT_OF_TIME":
      return { label: "Stopped: took too long", tone: "notice" };
    case "NO_PROGRESS":
      return { label: "Stopped: found nothing new", tone: "notice" };
    case "SOURCE_MISSING":
      return { label: "Partly answered", tone: "notice" };
    case "SOURCE_CUT":
      return { label: "Email only partly read", tone: "notice" };
    case "NO_DECISION":
      return { label: "Not understood", tone: "error" };
    case "DECLINED":
      return { label: "Declined", tone: "notice" };
    case "STAGE_FAILED":
      return { label: "One step failed", tone: "error" };
    case "WORKER_FAILED":
      return status === "FAILED"
        ? { label: "Both helpers failed", tone: "error" }
        : { label: "One helper failed", tone: "notice" };
    case "WORKER_LIMIT":
      return { label: "A helper did not finish", tone: "notice" };
    case "NOT_COMPARED":
      return { label: "Not compared", tone: "notice" };
    case "INTERRUPTED":
      return { label: "Interrupted", tone: "notice" };
    case "CANNOT_CONTINUE":
      return { label: "Cannot continue", tone: "notice" };
    case "EMAIL_SENDING":
      return { label: "Checking the sending", tone: "notice" };
    case "EMAIL_SENT":
      return { label: "Sent", tone: "normal" };
    case "EMAIL_NOT_SENT":
      return { label: "Not sent", tone: "error" };
    case "EMAIL_UNKNOWN":
      return { label: "Not known whether sent", tone: "error" };
    case "CALENDAR_CHANGING":
      return { label: "Checking your calendar", tone: "notice" };
    case "CALENDAR_CHANGED":
      return { label: "Added to your calendar", tone: "normal" };
    case "CALENDAR_PARTLY_CHANGED":
      return { label: "Partly added", tone: "notice" };
    case "CALENDAR_NOT_CHANGED":
      return { label: "Not added", tone: "error" };
    case "CALENDAR_UNKNOWN":
      return { label: "Not known whether added", tone: "error" };
    case "APPROVAL_DENIED":
      return { label: "Denied", tone: "notice" };
    case "APPROVAL_EXPIRED":
      return { label: "Expired", tone: "notice" };
    case "APPROVAL_REPLACED":
      return { label: "Replaced", tone: "notice" };
    case "APPROVAL_CANCELLED":
      return { label: "Cancelled", tone: "notice" };
    case "USE_CARD":
      return { label: "Use the card", tone: "notice" };
    case "EMAIL_NOT_POSSIBLE":
      return { label: "Not possible", tone: "notice" };
    case "NO_EVENT":
      return { label: "No event", tone: "notice" };
    case "CREATING_NOT_ALLOWED":
    case "SENDING_NOT_ALLOWED":
      return { label: "Permission missing", tone: "notice" };
    case "URGENT_EMAIL":
      return { label: "Urgent", tone: "notice" };
    case "HOURLY_UPDATE":
      return { label: "Hourly update", tone: "normal" };
    case "WATCH_NOTICE":
      return { label: "Notice", tone: "notice" };
    case "PATTERN_NOT_AVAILABLE":
      return { label: "Not available yet", tone: "notice" };
  }
  switch (status) {
    case "COMPLETED":
      return { label: "Done", tone: "normal" };
    case "PARTIAL":
      return { label: "Partly done", tone: "notice" };
    case "LIMIT_REACHED":
      return { label: "Limit reached", tone: "notice" };
    case "WAITING_APPROVAL":
      return { label: "Waiting for approval", tone: "notice" };
    case "FAILED":
      return { label: "Failed", tone: "error" };
    default:
      return { label: status, tone: "notice" };
  }
}

export function pathText({ selectedPattern, workflow }: Route): string {
  switch (selectedPattern) {
    case "WORKFLOW":
      return workflow ? `Workflow ${workflow}` : "Workflow";
    case "SINGLE_AGENT":
      return "Single agent";
    case "MULTI_AGENT":
      return "Multi-agent";
    case "DIRECT_TOOL":
      return "Direct lookup";
    case "ANSWER_FROM_CONTEXT":
      return "From the conversation";
    case "CLARIFY":
      return "Ask back";
    case "DENY":
      return "Decline";
    default:
      return selectedPattern;
  }
}

/** For an answer of the backend that is not a run. */
export function problemFrom(status: number, code: string | undefined): ProblemCode {
  if (status === 401) return "SIGNED_OUT";
  if (status === 400 && code === "INVALID_REQUEST") return "NOT_ACCEPTED";
  if (status === 400 && code === "INVALID_CONVERSATION") return "CONVERSATION_CLOSED";
  return "BACKEND_FAILED";
}
