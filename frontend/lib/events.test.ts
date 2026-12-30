import assert from "node:assert/strict";
import { describe, test } from "node:test";
import {
  approveLabel,
  type CalendarEvent,
  dayOf,
  eventInputs,
  type EventInput,
  eventProblem,
  eventResult,
  eventsEnd,
  movedEnd,
  overlapText,
  periodOf,
  problemOf,
} from "./events.ts";

const input = (values: Partial<EventInput> = {}): EventInput => ({
  position: 1,
  title: "Họp Alpha",
  start: "2026-12-31T10:00",
  end: "2026-12-31T11:00",
  location: "",
  ...values,
});

const event = (values: Partial<CalendarEvent> = {}): CalendarEvent => ({
  ...input(),
  kind: "CREATE",
  oldStart: null,
  oldEnd: null,
  ticked: true,
  zone: "Asia/Ho_Chi_Minh",
  endIsDefault: true,
  description: "From an email",
  source: null,
  sourcePosition: null,
  overlaps: [],
  state: "DONE",
  reason: null,
  ...values,
});

describe("the values of an event", () => {
  test("can be created when title, time and location are possible", () => {
    assert.equal(problemOf(input()), null);
    assert.equal(problemOf(input({ title: " " })), "TITLE");
    assert.equal(problemOf(input({ title: "x".repeat(201) })), "TITLE");
    assert.equal(problemOf(input({ location: "Room\n3" })), "LOCATION");
    assert.equal(problemOf(input({ start: "" })), "TIME_NOT_REAL");
    assert.equal(problemOf(input({ start: "2027-02-30T10:00" })), "TIME_NOT_REAL");
    assert.equal(problemOf(input({ end: "2026-12-31T10:00" })), "END_BEFORE_START");
  });

  test("of a move only look at the time", () => {
    assert.equal(problemOf(input({ title: "" }), "MOVE"), null);
    assert.equal(problemOf(input({ end: "2026-12-31T10:00" }), "MOVE"), "END_BEFORE_START");
  });

  test("have a text for every problem, also for an unknown one", () => {
    assert.match(eventProblem("IN_THE_PAST"), /already over/);
    assert.match(eventProblem("SOMETHING_NEW"), /cannot create this event/);
  });

  test("keep their length when the start moves", () => {
    assert.equal(movedEnd("2026-12-31T10:00", "2026-12-31T10:30", "2026-12-31T23:45"), "2027-01-01T00:15");
    assert.equal(movedEnd("2026-12-31T10:00", "2026-12-31T10:30", ""), "2026-12-31T10:30");
  });

  test("are accepted by an action only in the right form", () => {
    assert.deepEqual(eventInputs([{ ...input(), guests: ["eve@example.com"] }]), [input()]);
    for (const wrong of [null, "x", [], [null], [{ ...input(), title: 5 }], [{ ...input(), position: 1.5 }], Array(6).fill(input())]) {
      assert.equal(eventInputs(wrong), null, JSON.stringify(wrong));
    }
  });
});

describe("the texts of an event", () => {
  test("name the weekday, and both days when it ends on another one", () => {
    assert.equal(dayOf("2026-12-31T10:00:00"), "Thu, 31/12/2026");
    assert.equal(dayOf(""), "");
    assert.equal(periodOf("2026-12-31T10:00:00", "2026-12-31T11:00:00"), "Thu, 31/12/2026, 10:00–11:00");
    assert.equal(periodOf("2026-12-31T23:30", "2027-01-01T00:30"), "Thu, 31/12/2026, 23:30 – Fri, 01/01/2027, 00:30");
    assert.equal(
      overlapText({ title: "Design review", start: "2026-12-31T10:30", end: "2026-12-31T11:30" }),
      "Overlaps with “Design review”, Thu, 31/12/2026, 10:30–11:30",
    );
  });

  test("say what became of each event", () => {
    assert.equal(eventResult(event()), "Added to your calendar");
    assert.equal(eventResult(event({ ticked: false, state: "PROPOSED" })), "Not chosen");
    assert.equal(eventResult(event({ state: "NOT_DONE", reason: "ALREADY_THERE" })), "Not added: it is already in your calendar.");
    assert.match(eventResult(event({ state: "UNKNOWN" })), /Not known/);
  });

  test("speak of moving when an event was moved", () => {
    assert.equal(eventResult(event({ kind: "MOVE" })), "Moved in your calendar");
    assert.match(eventResult(event({ kind: "MOVE", state: "NOT_DONE", reason: "EVENT_CHANGED" })), /^Not moved: the event was changed or deleted/);
    assert.equal(approveLabel(["CREATE"]), "Approve and create");
    assert.equal(approveLabel(["MOVE", "MOVE"]), "Approve and move");
    assert.equal(approveLabel(["MOVE", "CREATE"]), "Approve changes");
    assert.equal(eventsEnd("SENT", [event({ kind: "MOVE" })], false)?.text, "I changed your calendar.");
  });
});

describe("the end of a card with events", () => {
  test("claims that everything was added only when it was", () => {
    assert.equal(eventsEnd("WAITING", [event()], false), null);
    assert.equal(eventsEnd("SENT", [event(), event({ ticked: false, state: "PROPOSED" })], false)?.stopReason, "CALENDAR_CHANGED");
    assert.equal(eventsEnd("SENT", [event(), event({ state: "NOT_DONE" })], false)?.stopReason, "CALENDAR_PARTLY_CHANGED");
    for (const state of ["DENIED", "EXPIRED", "REPLACED", "CANCELLED"]) {
      assert.match(eventsEnd(state, [event()], false)?.text ?? "", /calendar was not changed/, state);
    }
  });
});
