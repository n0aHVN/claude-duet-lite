/** The rules of a card, and of the email on it. Node tests them directly, so the only import names its file. */

import { type CalendarEvent, eventsEnd, type EventProblem } from "./events.ts";

/** Same limit as the backend, which also counts UTF-16 units. */
export const MAX_EMAIL_LENGTH = 2000;

/** For a new email. A reply keeps the subject of the answered one. */
export const MAX_SUBJECT_LENGTH = 200;

export type CardState =
  | "WAITING"
  | "SENDING"
  | "SENT"
  | "FAILED"
  | "UNKNOWN"
  | "DENIED"
  | "EXPIRED"
  | "REPLACED"
  | "CANCELLED";

/** An email or events as the backend saved them. After Google was disconnected the content is null and there are no events. */
export type Card = {
  id: string;
  kind: "REPLY" | "NEW_EMAIL" | "EVENTS";
  state: CardState;
  recipient: string | null;
  recipientName: string | null;
  subject: string | null;
  text: string | null;
  /** The line of the email that is answered. */
  answers: string | null;
  warning: string | null;
  /** Empty for an email. */
  events: CalendarEvent[];
  /** The card stands below a daily brief, whose text stays. */
  fromBrief: boolean;
  /** The card that this one took the place of after a correction in the chat. */
  replaces: string | null;
  expiresAt: string;
  decidedAt: string | null;
};

/** Why nothing was decided. */
export const CARD_PROBLEMS = {
  INVALID_TEXT: "This text cannot be sent. Change it, then try again.",
  INVALID_SUBJECT: `This subject cannot be sent. Write 1 to ${MAX_SUBJECT_LENGTH} characters in one line, then try again.`,
  NOT_FOUND: "This email is no longer there. Load the page again.",
  SIGNED_OUT: "You are signed out, so nothing was sent. Sign in in a new tab, then come back and try again.",
  UNREACHABLE: "The backend does not answer, so nothing was sent. Check that it is running, then try again.",
  FAILED: "The app had an error. Load the page again to see what became of this email.",
} as const;

export type CardProblem = keyof typeof CARD_PROBLEMS;

/** {@code NO_REPLY}: the button may have worked, so the page has to ask the app what became of the email. */
export type CardResult =
  | { card: Card }
  | { problem: CardProblem | "NO_REPLY" }
  | { problem: "INVALID_EVENTS"; events: EventProblem[] };

export function emailCharactersOver(text: string): number {
  return Math.max(0, text.length - MAX_EMAIL_LENGTH);
}

export function isSendableText(text: string): boolean {
  return text.trim() !== "" && emailCharactersOver(text) === 0;
}

/** The backend refuses line breaks and other control characters too. */
export function isSendableSubject(subject: string): boolean {
  return subject.trim() !== "" && subject.length <= MAX_SUBJECT_LENGTH && !/[\p{Cc}\u2028\u2029]/u.test(subject);
}

/** How long the card can still be approved. The backend checks the time again. */
export function millisecondsLeft(card: Card, now: number): number {
  return Math.max(0, Date.parse(card.expiresAt) - now);
}

/** What became of the email or the events, with the same stop reasons as the backend. Null while the user can decide. */
export function cardEnd({ kind, state, recipient, events, fromBrief }: Card): { stopReason: string; text: string } | null {
  if (kind === "EVENTS") return eventsEnd(state, events, fromBrief);
  switch (state) {
    case "WAITING":
      return null;
    case "SENDING":
      return { stopReason: "EMAIL_SENDING", text: "The app is finding out whether this email was sent." };
    case "SENT":
      return { stopReason: "EMAIL_SENT", text: `Sent${recipient ? ` to ${recipient}` : ""}.` };
    case "FAILED":
      return { stopReason: "EMAIL_NOT_SENT", text: "Not sent, because Gmail did not accept it. You can ask for it again." };
    case "UNKNOWN":
      return {
        stopReason: "EMAIL_UNKNOWN",
        text: "The app could not find out whether this email was sent. Please look in the Sent folder of Gmail before you ask for it again.",
      };
    case "DENIED":
      return { stopReason: "APPROVAL_DENIED", text: "You denied this email, so it was not sent." };
    case "EXPIRED":
      return { stopReason: "APPROVAL_EXPIRED", text: "The time to approve this email is over, so it was not sent. You can ask for it again." };
    case "REPLACED":
      return { stopReason: "APPROVAL_REPLACED", text: "A newer email took the place of this one, so it was not sent." };
    case "CANCELLED":
      return { stopReason: "APPROVAL_CANCELLED", text: "Google was disconnected, so this email was not sent." };
  }
}

/** For an answer of the backend that is not a card. */
export function cardProblemFrom(status: number, code: string | undefined): CardProblem {
  if (status === 401) return "SIGNED_OUT";
  if (status === 404) return "NOT_FOUND";
  if (status === 400 && (code === "INVALID_TEXT" || code === "INVALID_SUBJECT")) return code;
  return "FAILED";
}
