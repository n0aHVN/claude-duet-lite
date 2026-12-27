import assert from "node:assert/strict";
import { describe, test } from "node:test";
import { type OpenedSource, sourceView } from "./source.ts";

const email = (changes: Partial<OpenedSource> = {}): { source: OpenedSource } => ({
  source: {
    type: "GMAIL",
    startsAt: null,
    endsAt: null,
    allDay: null,
    text: ["moved to 15:00"],
    textState: "SHOWN",
    gmailUrl: "https://mail.google.com/mail/#all/m1",
    ...changes,
  },
});
const plain = (time: string) => time;

describe("an opened source", () => {
  test("shows exactly the passages and a link to Gmail", () => {
    assert.deepEqual(sourceView(email(), plain), {
      passages: ["moved to 15:00"],
      note: null,
      gmailUrl: "https://mail.google.com/mail/#all/m1",
    });
  });

  test("says when the email is gone or cannot be read", () => {
    const gone = sourceView(email({ textState: "GONE", text: [], gmailUrl: null }), plain);
    assert.match(gone.note ?? "", /no longer in Gmail/);
    assert.equal(gone.gmailUrl, null);
    assert.match(sourceView(email({ textState: "UNAVAILABLE", text: [] }), plain).note ?? "", /right now/);
  });

  test("gives the times of an event", () => {
    const event = { type: "CALENDAR", textState: "NONE", text: [], gmailUrl: null };
    assert.equal(
      sourceView(email({ ...event, startsAt: "14:00", endsAt: "15:00", allDay: false }), plain).note,
      "In Google Calendar: 14:00 – 15:00",
    );
    assert.match(sourceView(email({ ...event, allDay: true, startsAt: "x" }), plain).note ?? "", /whole day/);
  });

  test("never links to another site", () => {
    assert.equal(sourceView(email({ gmailUrl: "https://mail.google.com.example.com/" }), plain).gmailUrl, null);
    assert.equal(sourceView(email({ gmailUrl: "javascript:alert(1)" }), plain).gmailUrl, null);
  });

  test("says why nothing was opened", () => {
    assert.match(sourceView({ problem: "SIGNED_OUT" }, plain).note ?? "", /Sign in/);
    assert.match(sourceView({ problem: "NOT_FOUND" }, plain).note ?? "", /cannot be opened/);
    assert.match(sourceView({ problem: "FAILED" }, plain).note ?? "", /try again/);
  });
});
