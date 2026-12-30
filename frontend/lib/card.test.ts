import assert from "node:assert/strict";
import { describe, test } from "node:test";
import {
  type Card,
  type CardState,
  cardEnd,
  cardProblemFrom,
  emailCharactersOver,
  isSendableSubject,
  isSendableText,
  millisecondsLeft,
} from "./card.ts";

const card = (state: CardState): Card => ({
  id: "a1",
  kind: "REPLY",
  state,
  recipient: "lan@example.com",
  recipientName: "Lan",
  subject: "Re: Alpha",
  text: "I can join.",
  answers: null,
  warning: null,
  events: [],
  fromBrief: false,
  replaces: null,
  expiresAt: "2026-12-29T08:20:00Z",
  decidedAt: null,
});

describe("a card", () => {
  test("can only send a text of 1 to 2,000 characters", () => {
    assert.equal(isSendableText(" \n"), false);
    assert.equal(isSendableText("x".repeat(2000)), true);
    assert.equal(isSendableText("x".repeat(2001)), false);
    assert.equal(emailCharactersOver("x".repeat(2003)), 3);
  });

  test("can only send a subject of one line with 1 to 200 characters", () => {
    assert.equal(isSendableSubject("Họp Alpha"), true);
    assert.equal(isSendableSubject("x".repeat(200)), true);
    for (const subject of ["", "  ", "x".repeat(201), "a\nBcc: eve@example.com", "a\u2028b"]) {
      assert.equal(isSendableSubject(subject), false, JSON.stringify(subject));
    }
  });

  test("knows how long it is valid", () => {
    assert.equal(millisecondsLeft(card("WAITING"), Date.parse("2026-12-29T08:19:00Z")), 60_000);
    assert.equal(millisecondsLeft(card("WAITING"), Date.parse("2026-12-29T09:00:00Z")), 0);
  });

  test("says what became of the email, and claims a sending only when it was sent", () => {
    assert.equal(cardEnd(card("WAITING")), null);
    assert.equal(cardEnd(card("SENT"))?.text, "Sent to lan@example.com.");
    for (const state of ["FAILED", "DENIED", "EXPIRED", "REPLACED", "CANCELLED"] as const) {
      assert.match(cardEnd(card(state))?.text ?? "", /not sent/i, state);
    }
    for (const state of ["SENDING", "UNKNOWN"] as const) {
      assert.match(cardEnd(card(state))?.text ?? "", /whether this email was sent/, state);
    }
  });

  test("tells a wrong text from a missing card", () => {
    assert.equal(cardProblemFrom(400, "INVALID_TEXT"), "INVALID_TEXT");
    assert.equal(cardProblemFrom(400, "INVALID_SUBJECT"), "INVALID_SUBJECT");
    assert.equal(cardProblemFrom(404, "APPROVAL_NOT_FOUND"), "NOT_FOUND");
    assert.equal(cardProblemFrom(401, undefined), "SIGNED_OUT");
    assert.equal(cardProblemFrom(500, undefined), "FAILED");
  });
});
