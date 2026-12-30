"use client";

import { useEffect, useId, useRef, useState } from "react";
import { approveEventsAction, checkEventsAction, denyCardAction } from "@/app/actions";
import { SourceItem } from "@/components/Sources";
import { type Card, type CardResult, millisecondsLeft } from "@/lib/card";
import {
  approveLabel,
  type CalendarEvent,
  dayOf,
  EVENTS_CARD_PROBLEMS,
  type EventInput,
  eventProblem,
  eventResult,
  MAX_LOCATION_LENGTH,
  MAX_TITLE_LENGTH,
  movedEnd,
  type Overlap,
  overlapText,
  periodOf,
  problemOf,
  timeProblemOf,
  toMinute,
} from "@/lib/events";

const TIME = new Intl.DateTimeFormat(undefined, { timeStyle: "short" });

/** How long the user must have stopped typing before the app looks in the calendar. */
const CHECK_AFTER_MS = 600;

/** One event as the user changed it. {@code check} says what is known about the overlaps of its time. */
type Draft = EventInput & {
  ticked: boolean;
  check: "KNOWN" | "RUNNING" | "NOT_CHECKED";
  overlaps: Overlap[];
  /** A code of the backend. It is gone with the next change. */
  problem: string | null;
};

function draftOf(event: CalendarEvent): Draft {
  const { position, ticked, title, location, overlaps } = event;
  return {
    position,
    ticked,
    title,
    location,
    start: toMinute(event.start),
    end: toMinute(event.end),
    check: "KNOWN",
    overlaps,
    problem: null,
  };
}

const inputOf = ({ position, title, start, end, location }: Draft): EventInput => ({ position, title, start, end, location });

/**
 * Events that wait for the user, or what became of them. Creates exactly the ticked ones with the values in the boxes. What
 * came from an email or a model is shown as text only.
 */
export function EventsCard({
  card,
  runId,
  signInUrl,
  onChange,
}: {
  card: Card;
  runId: string;
  signInUrl: string;
  onChange: (card: Card) => void;
}) {
  const [drafts, setDrafts] = useState(() => card.events.map(draftOf));
  const [busy, setBusy] = useState<"approve" | "deny" | null>(null);
  const [problem, setProblem] = useState<string | null>(null);
  const timers = useRef(new Map<number, ReturnType<typeof setTimeout>>());
  const open = card.state === "WAITING";
  const ticked = drafts.filter((draft) => draft.ticked);

  useEffect(() => {
    // While the app creates, only its answer says what became of the events
    if (!open || busy !== null) return;
    const timer = setTimeout(() => onChange({ ...card, state: "EXPIRED" }), millisecondsLeft(card, Date.now()));
    return () => clearTimeout(timer);
  }, [open, busy, card, onChange]);

  useEffect(() => {
    const waiting = timers.current;
    return () => waiting.forEach((timer) => clearTimeout(timer));
  }, []);

  function change(position: number, values: Partial<Draft>) {
    setProblem(null);
    setDrafts((all) => all.map((draft) => (draft.position === position ? { ...draft, problem: null, ...values } : draft)));
  }

  function changeTime(draft: Draft, start: string, end: string) {
    clearTimeout(timers.current.get(draft.position));
    const input = { ...inputOf(draft), start, end };
    if (timeProblemOf(start, end) !== null) {
      change(draft.position, { start, end, check: "NOT_CHECKED", overlaps: [] });
      return;
    }
    change(draft.position, { start, end, check: "RUNNING", overlaps: [] });
    timers.current.set(draft.position, setTimeout(() => void look(input), CHECK_AFTER_MS));
  }

  async function look(input: EventInput) {
    const checks = await checkEventsAction(card.id, [input]).catch(() => null);
    const found = checks?.find((check) => check.position === input.position);
    setDrafts((all) =>
      all.map((draft) =>
        // The user may have changed the time again meanwhile
        draft.position === input.position && draft.start === input.start && draft.end === input.end
          ? {
              ...draft,
              check: found?.checked ? "KNOWN" : "NOT_CHECKED",
              overlaps: found?.overlaps ?? [],
              // The title can have changed since, and the page checks it itself
              problem: found?.problem === "TITLE" || found?.problem === "LOCATION" ? null : (found?.problem ?? null),
            }
          : draft,
      ),
    );
  }

  async function decide(button: "approve" | "deny") {
    setBusy(button);
    setProblem(null);
    let result: CardResult;
    try {
      result = await (button === "approve" ? approveEventsAction(card.id, ticked.map(inputOf)) : denyCardAction(card.id));
    } catch {
      result = { problem: "NO_REPLY" };
    }
    setBusy(null);
    if ("card" in result) onChange(result.card);
    else if (result.problem === "NO_REPLY") onChange({ ...card, state: "SENDING" });
    else {
      setProblem(result.problem);
      if (result.problem === "INVALID_EVENTS") {
        const codes = new Map(result.events.map(({ position, code }) => [position, code]));
        setDrafts((all) => all.map((draft) => ({ ...draft, problem: codes.get(draft.position) ?? null })));
      }
    }
  }

  if (card.events.length === 0) return null;
  const kindOf = (draft: Draft) => card.events.find(({ position }) => position === draft.position)?.kind ?? "CREATE";
  const possible = ticked.length > 0 && ticked.every((draft) => problemOf(draft, kindOf(draft)) === null && draft.check !== "RUNNING");
  const [moves, creates] = ["MOVE", "CREATE"].map((kind) => card.events.some((event) => event.kind === kind));
  return (
    <section aria-label="Calendar events" className="flex w-full flex-col gap-3 rounded-xl border border-current/25 p-4 text-sm">
      {open && (
        <p>
          {creates && "The ticked new events will be created in your Google Calendar. "}
          {moves && "The ticked events that you have already get their new time. "}
          Nobody is {moves ? "invited or informed" : "invited"}.
        </p>
      )}
      <ul className="flex flex-col gap-4">
        {card.events.map((event) => {
          const draft = drafts.find(({ position }) => position === event.position);
          return (
            <li key={event.position} className="flex flex-col gap-1.5">
              {open && draft ? (
                <Editable
                  event={event}
                  draft={draft}
                  disabled={busy !== null}
                  onChange={(values) => change(event.position, values)}
                  onChangeTime={(start, end) => changeTime(draft, start, end)}
                />
              ) : (
                <Decided event={event} result={["SENT", "FAILED", "UNKNOWN"].includes(card.state) ? eventResult(event) : null} />
              )}
              <p className="whitespace-pre-wrap opacity-70 wrap-anywhere">{event.description}</p>
              {event.source !== null &&
                (event.sourcePosition !== null ? (
                  <div>
                    <SourceItem runId={runId} source={{ position: event.sourcePosition, line: event.source }} />
                  </div>
                ) : (
                  <p className="wrap-anywhere">{event.source}</p>
                ))}
            </li>
          );
        })}
      </ul>
      {open && (
        <>
          <p className="text-xs opacity-70">
            You can change {creates ? "title, start, end and location" : "start and end"}
            {creates && moves && " of a new event, and start and end of the others"}. Valid until{" "}
            <time dateTime={card.expiresAt} suppressHydrationWarning>
              {TIME.format(new Date(card.expiresAt))}
            </time>
            .
          </p>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              disabled={busy !== null || !possible}
              onClick={() => void decide("approve")}
              className="rounded-lg bg-foreground px-4 py-2 font-medium text-background disabled:opacity-40"
            >
              {busy === "approve" ? "Working…" : approveLabel(ticked.length > 0 ? ticked.map(kindOf) : card.events.map(({ kind }) => kind))}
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
          {ticked.length === 0 && <p>{eventProblem("NOTHING_TICKED")}</p>}
          {problem && (
            <p role="alert" className="text-red-700 dark:text-red-400">
              {EVENTS_CARD_PROBLEMS[problem] ?? EVENTS_CARD_PROBLEMS.FAILED}{" "}
              {problem === "SIGNED_OUT" && (
                <a href={signInUrl} target="_blank" rel="noopener" className="underline underline-offset-4">
                  Sign in with Google
                </a>
              )}
            </p>
          )}
        </>
      )}
    </section>
  );
}

const BOX = "w-full rounded-lg border border-current/25 bg-transparent p-2";

function Editable({
  event,
  draft,
  disabled,
  onChange,
  onChangeTime,
}: {
  event: CalendarEvent;
  draft: Draft;
  disabled: boolean;
  onChange: (values: Partial<Draft>) => void;
  onChangeTime: (start: string, end: string) => void;
}) {
  const id = useId();
  const problem = draft.ticked ? (problemOf(draft, event.kind) ?? draft.problem) : null;
  const usesDefault = event.endIsDefault && draft.start === toMinute(event.start) && draft.end === toMinute(event.end);
  return (
    <>
      <label className="flex items-center gap-2 font-medium wrap-anywhere">
        <input
          type="checkbox"
          checked={draft.ticked}
          disabled={disabled}
          onChange={({ target }) => onChange({ ticked: target.checked })}
          className="size-4 shrink-0"
        />
        <span>
          {event.kind === "MOVE" ? "Move: " : <span className="sr-only">Create </span>}
          {event.title}
        </span>
      </label>
      <OldTime event={event} />
      {draft.ticked && (
        <>
          {event.kind === "CREATE" && (
            <label className="flex flex-col gap-1">
              <span className="opacity-70">Title</span>
              <input
                type="text"
                value={draft.title}
                maxLength={MAX_TITLE_LENGTH}
                aria-describedby={id}
                disabled={disabled}
                onChange={({ target }) => onChange({ title: target.value })}
                className={BOX}
              />
            </label>
          )}
          <div className="grid gap-2 sm:grid-cols-2">
            <label className="flex flex-col gap-1">
              <span className="opacity-70">{event.kind === "MOVE" ? "New start" : "Start"}: {dayOf(draft.start)}</span>
              <input
                type="datetime-local"
                value={draft.start}
                aria-describedby={id}
                disabled={disabled}
                onChange={({ target }) => onChangeTime(target.value, movedEnd(draft.start, draft.end, target.value))}
                className={BOX}
              />
            </label>
            <label className="flex flex-col gap-1">
              <span className="opacity-70">
                {event.kind === "MOVE" ? "New end" : "End"}: {dayOf(draft.end)}
                {usesDefault && " (60 minutes, default)"}
              </span>
              <input
                type="datetime-local"
                value={draft.end}
                aria-describedby={id}
                disabled={disabled}
                onChange={({ target }) => onChangeTime(draft.start, target.value)}
                className={BOX}
              />
            </label>
          </div>
          {event.kind === "CREATE" && (
            <label className="flex flex-col gap-1">
              <span className="opacity-70">Location</span>
              <input
                type="text"
                value={draft.location}
                maxLength={MAX_LOCATION_LENGTH}
                aria-describedby={id}
                disabled={disabled}
                onChange={({ target }) => onChange({ location: target.value })}
                className={BOX}
              />
            </label>
          )}
          <p className="opacity-70">Time zone: {event.zone}</p>
          <div id={id} role="status">
            {problem !== null && <p className="text-red-700 dark:text-red-400">{eventProblem(problem)}</p>}
            {problem === null && draft.check === "RUNNING" && <p className="opacity-70">Looking in your calendar…</p>}
            {problem === null && draft.check === "NOT_CHECKED" && (
              <p className="text-amber-900 dark:text-amber-200">
                This time was not checked, so the app does not know whether it overlaps with another event.
              </p>
            )}
            {draft.overlaps.map((overlap, index) => (
              <p key={index} className="text-amber-900 wrap-anywhere dark:text-amber-200">
                {overlapText(overlap)}
              </p>
            ))}
          </div>
        </>
      )}
    </>
  );
}

function OldTime({ event }: { event: CalendarEvent }) {
  return event.oldStart !== null && event.oldEnd !== null ? <p>Old time: {periodOf(event.oldStart, event.oldEnd)}</p> : null;
}

function Decided({ event, result }: { event: CalendarEvent; result: string | null }) {
  return (
    <>
      <p className="font-medium wrap-anywhere">
        {event.kind === "MOVE" && "Move: "}
        {event.title}
      </p>
      <OldTime event={event} />
      <p>
        {event.kind === "MOVE" && "New time: "}
        {periodOf(event.start, event.end)} ({event.zone})
      </p>
      {event.location && <p className="wrap-anywhere">{event.location}</p>}
      {result && <p>{result}</p>}
    </>
  );
}
