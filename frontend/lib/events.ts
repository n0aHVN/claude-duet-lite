/** The rules of the card on which the user approves calendar events. Without imports, so that Node can test them directly. */

/** Same limits as the backend, which checks every value again. */
export const MAX_TITLE_LENGTH = 200;
export const MAX_LOCATION_LENGTH = 200;
export const MAX_EVENTS = 5;

/** Times have no zone, such as 2026-12-31T10:00. They count in the zone of the event. */
export type Overlap = { title: string; start: string; end: string };

export type EventState = "PROPOSED" | "STARTED" | "DONE" | "NOT_DONE" | "UNKNOWN";

/** One event of a card as the backend saved it. */
export type CalendarEvent = {
  position: number;
  /** MOVE gives an event of the calendar another time. Its title and place stay as they are. */
  kind: "CREATE" | "MOVE";
  ticked: boolean;
  title: string;
  start: string;
  end: string;
  /** The time before a move. */
  oldStart: string | null;
  oldEnd: string | null;
  zone: string;
  /** The email names no end, so the app chose 60 minutes. */
  endIsDefault: boolean;
  location: string;
  description: string;
  /** The line of the source email and its number among the sources of the run. */
  source: string | null;
  sourcePosition: number | null;
  overlaps: Overlap[];
  state: EventState;
  reason: string | null;
};

/** What the user sees of one event when they press the button. */
export type EventInput = { position: number; title: string; start: string; end: string; location: string };

export type EventProblem = { position: number | null; code: string };

/** {@code checked} is false when the calendar could not be read for this time. */
export type EventCheck = { position: number; problem: string | null; checked: boolean; overlaps: Overlap[] };

const EVENT_PROBLEMS: Record<string, string> = {
  NOTHING_TICKED: "Tick at least one event.",
  UNKNOWN_POSITION: "This event is no longer on the card. Load the page again.",
  TITLE: `Write a title of 1 to ${MAX_TITLE_LENGTH} characters.`,
  LOCATION: `The location can have at most ${MAX_LOCATION_LENGTH} characters.`,
  TIME_NOT_REAL: "Enter a real date and time for start and end.",
  IN_THE_PAST: "The start is already over. Choose a later one.",
  TOO_FAR: "The start is more than one year ahead. Choose an earlier one.",
  END_BEFORE_START: "The end must be after the start.",
  TOO_LONG: "An event can last at most 24 hours.",
  NOT_EDITABLE: "Only the time of this event can change here. Load the page again.",
};

export function eventProblem(code: string): string {
  return EVENT_PROBLEMS[code] ?? "The app cannot create this event as it is. Change it, then try again.";
}

/** The page only looks at what it can know for sure. Null when the backend has to decide. */
export function problemOf({ title, start, end, location }: EventInput, kind: CalendarEvent["kind"] = "CREATE"): string | null {
  // The title of an event that exists already may be anything
  if (kind === "MOVE") return timeProblemOf(start, end);
  if (title.trim() === "" || !isLine(title, MAX_TITLE_LENGTH)) return "TITLE";
  if (!isLine(location, MAX_LOCATION_LENGTH)) return "LOCATION";
  return timeProblemOf(start, end);
}

export function timeProblemOf(start: string, end: string): string | null {
  if (minutes(start) === null || minutes(end) === null) return "TIME_NOT_REAL";
  // Both have the same form, so their order as text is their order in time
  return end > start ? null : "END_BEFORE_START";
}

function isLine(text: string, longest: number): boolean {
  return text.length <= longest && !/[\p{Cc}\u2028\u2029]/u.test(text);
}

/** Cuts the seconds, as a time box of the browser writes it. */
export function toMinute(time: string): string {
  return time.slice(0, 16);
}

/** Minutes since 1970 as if the time were in UTC, so that no zone of the browser takes part. Null when it is no time. */
function minutes(time: string): number | null {
  if (!/^\d{4}-\d\d-\d\dT\d\d:\d\d$/.test(time)) return null;
  const parsed = Date.parse(`${time}Z`);
  // JavaScript turns 30 February into 2 March
  return !Number.isNaN(parsed) && new Date(parsed).toISOString().startsWith(time) ? parsed / 60_000 : null;
}

/** The end after the user moved the start: the event keeps its length. */
export function movedEnd(oldStart: string, oldEnd: string, start: string): string {
  const [from, to, now] = [minutes(oldStart), minutes(oldEnd), minutes(start)];
  if (from === null || to === null || now === null || to <= from) return oldEnd;
  return toMinute(new Date((now + to - from) * 60_000).toISOString());
}

const DAY = new Intl.DateTimeFormat("en-GB", {
  weekday: "short",
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
  timeZone: "UTC",
});

/** Such as "Thu, 31/12/2026". Empty when it is no time. */
export function dayOf(time: string): string {
  const at = minutes(toMinute(time));
  return at === null ? "" : DAY.format(at * 60_000);
}

/** Such as "Thu, 31/12/2026, 10:00–11:00". */
export function periodOf(start: string, end: string): string {
  const clock = (time: string) => time.slice(11, 16);
  return dayOf(start) === dayOf(end)
    ? `${dayOf(start)}, ${clock(start)}–${clock(end)}`
    : `${dayOf(start)}, ${clock(start)} – ${dayOf(end)}, ${clock(end)}`;
}

export function overlapText({ title, start, end }: Overlap): string {
  return `Overlaps with “${title}”, ${periodOf(start, end)}`;
}

const REASONS: Record<string, string> = {
  ALREADY_THERE: "it is already in your calendar",
  REFUSED: "Google did not accept it",
  NO_PERMISSION: "the app is not allowed to create events. Connect Google again on the start page",
  CALENDAR_UNREADABLE: "your calendar could not be read",
  TOO_LATE: "it took too long, so the app stopped before doing it",
  EVENT_CHANGED: "the event was changed or deleted in Google Calendar in the meantime",
};

/** The button says what it does with the ticked events. */
export function approveLabel(kinds: CalendarEvent["kind"][]): string {
  if (!kinds.includes("MOVE")) return "Approve and create";
  return kinds.includes("CREATE") ? "Approve changes" : "Approve and move";
}

/** What became of one event after the user approved the card. */
export function eventResult({ kind, ticked, state, reason }: Pick<CalendarEvent, "kind" | "ticked" | "state" | "reason">): string {
  if (!ticked) return "Not chosen";
  const move = kind === "MOVE";
  switch (state) {
    case "DONE":
      return move ? "Moved in your calendar" : "Added to your calendar";
    case "NOT_DONE":
      return `Not ${move ? "moved" : "added"}: ${REASONS[reason ?? ""] ?? "the app does not know why"}.`;
    case "UNKNOWN":
      return `Not known whether it was ${move ? "moved" : "added"}. Please look in Google Calendar.`;
    default:
      return move ? "Not moved yet" : "Not added yet";
  }
}

/** What became of a card with events, with the same stop reasons as the backend. Null while the user can decide. */
export function eventsEnd(state: string, events: CalendarEvent[], fromBrief: boolean): { stopReason: string; text: string } | null {
  const moves = events.some((event) => event.ticked && event.kind === "MOVE");
  switch (state) {
    case "SENDING":
      return {
        stopReason: "CALENDAR_CHANGING",
        text: `The app is finding out whether ${moves ? "your calendar was changed" : "the events were added to your calendar"}.`,
      };
    case "SENT": {
      const missing = events.some((event) => event.ticked && event.state === "NOT_DONE");
      return missing
        ? { stopReason: "CALENDAR_PARTLY_CHANGED", text: `${moves ? "I made only some of the changes in" : "I added only some events to"} your calendar. The card says why.` }
        : { stopReason: "CALENDAR_CHANGED", text: moves ? "I changed your calendar." : "I added this to your calendar." };
    }
    case "FAILED":
      return { stopReason: "CALENDAR_NOT_CHANGED", text: `${moves ? "I changed nothing in" : "I added nothing to"} your calendar. The card says why.` };
    case "UNKNOWN":
      return {
        stopReason: "CALENDAR_UNKNOWN",
        text: `I could not find out whether every event was ${moves ? "changed in" : "added to"} your calendar. Please look there before you try again.`,
      };
    case "DENIED":
      return { stopReason: "APPROVAL_DENIED", text: "You denied the card, so your calendar was not changed." };
    case "EXPIRED":
      return {
        stopReason: "APPROVAL_EXPIRED",
        text: "The time to approve the events was over, so your calendar was not changed. You can ask me again.",
      };
    case "REPLACED":
      return {
        stopReason: "APPROVAL_REPLACED",
        text: `${fromBrief ? "A newer brief" : "A corrected card"} took the place of this card, so your calendar was not changed.`,
      };
    case "CANCELLED":
      return { stopReason: "APPROVAL_CANCELLED", text: "Google was disconnected, so your calendar was not changed." };
    default:
      return null;
  }
}

/** Why nothing was decided about a card with events. */
export const EVENTS_CARD_PROBLEMS: Record<string, string> = {
  INVALID_EVENTS: "Nothing was changed yet. Correct the marked events, then try again.",
  NOT_FOUND: "This card is no longer there. Load the page again.",
  SIGNED_OUT: "You are signed out, so nothing was changed. Sign in in a new tab, then come back and try again.",
  UNREACHABLE: "The backend does not answer, so nothing was changed. Check that it is running, then try again.",
  FAILED: "The app had an error. Load the page again to see what became of these events.",
};

/** For input that did not have to come from the page. Null when it is no list of events. */
export function eventInputs(value: unknown): EventInput[] | null {
  if (!Array.isArray(value) || value.length === 0 || value.length > MAX_EVENTS) return null;
  const events: EventInput[] = [];
  for (const one of value as unknown[]) {
    if (typeof one !== "object" || one === null) return null;
    const { position, title, start, end, location } = one as Record<string, unknown>;
    if (typeof position !== "number" || !Number.isInteger(position)) return null;
    if (typeof title !== "string" || typeof start !== "string" || typeof end !== "string" || typeof location !== "string") return null;
    events.push({ position, title, start, end, location });
  }
  return events;
}
