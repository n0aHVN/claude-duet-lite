/** The rules of the chat page. Without imports, so that Node can test them directly. */

/** Same limit as the backend, which also counts UTF-16 units. */
export const MAX_REQUEST_LENGTH = 2000;

export type Route = { selectedPattern: string; workflow: string | null; reason: string };

/** The part of the backend's answer that the page shows. */
export type RunReply = {
  conversationId: string;
  status: string;
  stopReason: string | null;
  reply: string;
  /** Null when the model failed before a path was selected. */
  route: Route | null;
};

/** A message of a loaded conversation. Without a reply, {@code reply} and {@code status} are null. */
export type SavedMessage = {
  request: string;
  reply: string | null;
  status: string | null;
  stopReason: string | null;
  route: Route | null;
};

/** The latest conversation of the user, oldest message first. */
export type SavedConversation = { id: string; messages: SavedMessage[] };

/** Why there is no reply. */
export const PROBLEMS = {
  UNREACHABLE: "The backend or its database does not answer, so nothing was sent. Check that both are running, then send again.",
  SIGNED_OUT: "You are signed out, so nothing was sent. Sign in in the new tab, then come back and send again.",
  NO_REPLY: "No reply came back. The app may still have handled the request. Send it again only if you need to.",
  NOT_ACCEPTED: "The app did not accept this text. Change it, then send again.",
  CONVERSATION_CLOSED: "This conversation can no longer be continued. Your next message starts a new one.",
  BACKEND_FAILED: "The app had an error and gave no reply. Please try again.",
} as const;

export type ProblemCode = keyof typeof PROBLEMS;

export type SendResult = { run: RunReply } | { problem: ProblemCode };

export type Tone = "normal" | "question" | "notice" | "error";

export type Message =
  | { kind: "user"; text: string }
  | { kind: "reply"; text: string; label: string; tone: Tone; path: string | null; reason: string | null };

export type Conversation = {
  messages: Message[];
  draft: string;
  /** The conversation that the next message belongs to. Null starts a new one. */
  conversationId: string | null;
  sending: boolean;
  problem: ProblemCode | null;
};

export type ConversationEvent =
  | { type: "write"; draft: string }
  | { type: "send" }
  | { type: "reply"; run: RunReply }
  | { type: "problem"; code: ProblemCode }
  | { type: "new" };

export const newConversation: Conversation = {
  messages: [],
  draft: "",
  conversationId: null,
  sending: false,
  problem: null,
};

/** The page after it was loaded. Null when the user has no conversation yet. */
export function openConversation(saved: SavedConversation | null): Conversation {
  if (saved === null) return newConversation;
  return {
    ...newConversation,
    conversationId: saved.id,
    messages: saved.messages.flatMap((message) => [{ kind: "user", text: message.request }, savedReply(message)]),
  };
}

/** Whether the app waits for an answer. The next message may still ask something else. */
export function isAsked(state: Conversation): boolean {
  const last = state.messages.at(-1);
  return !state.sending && last?.kind === "reply" && last.tone === "question";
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
        messages: [...state.messages, replyMessage(event.run)],
        conversationId: event.run.conversationId,
        sending: false,
      };
    case "problem": {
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
      return state.sending ? state : { ...newConversation, draft: state.draft };
  }
}

function savedReply({ reply, status, stopReason, route }: SavedMessage): Message {
  if (status === null) {
    return {
      kind: "reply",
      text: "There is no reply yet. If the app was stopped while it worked, send the message again.",
      label: "No reply",
      tone: "notice",
      path: null,
      reason: null,
    };
  }
  return replyMessage({ status, stopReason, reply: reply ?? "", route });
}

function replyMessage(run: Omit<RunReply, "conversationId">): Message {
  return {
    kind: "reply",
    text: run.reply,
    ...replyLabel(run.status, run.stopReason),
    path: run.route && pathText(run.route),
    reason: run.route && run.route.reason,
  };
}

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
