import assert from "node:assert/strict";
import { describe, test } from "node:test";
import type { Card, CardState } from "./card.ts";
import {
  type ArrivedMessage,
  charactersOver,
  type Conversation,
  isAsked,
  isSendable,
  isWaiting,
  newConversation,
  newMessages,
  openConversation,
  pathText,
  type ProblemCode,
  problemFrom,
  PROBLEMS,
  reduce,
  replyLabel,
  type RunReply,
  type SavedMessage,
  sentText,
  type Worker,
  workerText,
} from "./conversation.ts";

const run = (changes: Partial<RunReply> = {}): RunReply => ({
  id: "r1",
  sources: [],
  workers: [],
  card: null,
  conversationId: "c1",
  status: "COMPLETED",
  stopReason: null,
  reply: "Here is the answer.",
  route: { selectedPattern: "SINGLE_AGENT", workflow: null, reason: "The next step depends on what is found" },
  ...changes,
});
const question = (conversationId: string) => run({ conversationId, stopReason: "CLARIFICATION_ASKED", reply: "Which meeting?" });

const write = (state: Conversation, draft: string) => reduce(state, { type: "write", draft });
const send = (state: Conversation, text: string) => reduce(write(state, text), { type: "send" });
const receive = (state: Conversation, reply: RunReply) => reduce(state, { type: "reply", run: reply });
const fail = (state: Conversation, code: ProblemCode) => reduce(state, { type: "problem", code });

describe("sending", () => {
  test("shows the message at once, empties the box and waits", () => {
    const state = send(newConversation, "  Prepare my daily brief \n");
    assert.deepEqual(state.messages, [{ kind: "user", text: "Prepare my daily brief" }]);
    assert.equal(state.draft, "");
    assert.equal(state.sending, true);
  });

  test("keeps messages and replies in order", () => {
    let state = receive(send(newConversation, "one"), run({ reply: "first" }));
    state = receive(send(state, "two"), run({ reply: "second" }));
    assert.deepEqual(
      state.messages.map((message) => message.text),
      ["one", "first", "two", "second"],
    );
    assert.equal(state.sending, false);
  });

  test("does nothing while another request is being handled", () => {
    const waiting = write(send(newConversation, "one"), "two");
    assert.equal(isSendable(waiting), false);
    assert.equal(reduce(waiting, { type: "send" }), waiting);
  });

  test("does not send an empty request", () => {
    for (const text of ["", "   ", "\n\t \n"]) {
      const state = write(newConversation, text);
      assert.equal(isSendable(state), false);
      assert.equal(reduce(state, { type: "send" }), state);
    }
  });

  test("sends 2000 characters but not 2001", () => {
    assert.equal(isSendable(write(newConversation, ` ${"a".repeat(2000)} `)), true);
    const long = write(newConversation, "a".repeat(2001));
    assert.equal(isSendable(long), false);
    assert.equal(charactersOver(long.draft), 1);
    assert.equal(reduce(long, { type: "send" }), long);
  });

  test("keeps markup as the characters that were received", () => {
    const text = "<img src=x onerror=alert(1)>\n<script>alert(2)</script>";
    const state = receive(send(newConversation, "hi"), run({ reply: text }));
    assert.equal(state.messages[1].text, text);
  });
});

describe("path", () => {
  test("names every pattern", () => {
    const texts = ["WORKFLOW", "SINGLE_AGENT", "MULTI_AGENT", "DIRECT_TOOL", "CLARIFY", "DENY", "ANSWER_FROM_CONTEXT"].map(
      (selectedPattern) => pathText({ selectedPattern, workflow: null, reason: "" }),
    );
    assert.deepEqual(texts, [
      "Workflow",
      "Single agent",
      "Multi-agent",
      "Direct lookup",
      "Ask back",
      "Decline",
      "From the conversation",
    ]);
  });

  test("adds the name of the workflow and passes on unknown patterns", () => {
    assert.equal(pathText({ selectedPattern: "WORKFLOW", workflow: "daily-brief", reason: "" }), "Workflow daily-brief");
    assert.equal(pathText({ selectedPattern: "SOMETHING_NEW", workflow: null, reason: "" }), "SOMETHING_NEW");
  });

  test("is missing when the model failed before a path was selected", () => {
    const state = receive(send(newConversation, "hi"), run({ status: "FAILED", stopReason: "MODEL_FAILED", route: null }));
    const reply = state.messages[1];
    assert.ok(reply.kind === "reply");
    assert.equal(reply.path, null);
    assert.equal(reply.reason, null);
  });
});

describe("conversation", () => {
  const asked = receive(send(newConversation, "Check the meeting"), question("c1"));

  test("starts without an ID and goes on with the one of the first reply", () => {
    assert.equal(send(newConversation, "one").conversationId, null);
    assert.equal(asked.conversationId, "c1");
    assert.equal(send(asked, "Monday").conversationId, "c1");
  });

  test("waits for an answer only after a question", () => {
    assert.equal(isAsked(newConversation), false);
    assert.equal(isAsked(asked), true);
    assert.equal(isAsked(send(asked, "Monday")), false);
    assert.equal(isAsked(receive(send(newConversation, "hi"), run({ stopReason: "HANDED_OVER" }))), true);
    for (const stopReason of [null, "DECLINED", "PATTERN_NOT_AVAILABLE", "MODEL_FAILED"]) {
      assert.equal(isAsked(receive(send(asked, "Monday"), run({ stopReason }))), false);
    }
  });

  test("can be started anew, which keeps only the text in the box", () => {
    const state = reduce(write(asked, "Something else"), { type: "new" });
    assert.deepEqual(state, { ...newConversation, draft: "Something else", left: true });
  });

  test("cannot be started anew while a reply is on its way", () => {
    const waiting = send(asked, "Monday");
    assert.equal(reduce(waiting, { type: "new" }), waiting);
  });

  test("goes on when a message was not delivered", () => {
    for (const code of ["UNREACHABLE", "SIGNED_OUT", "NOT_ACCEPTED", "BACKEND_FAILED"] as const) {
      const state = fail(send(asked, "Monday"), code);
      assert.equal(state.conversationId, "c1");
      assert.equal(isAsked(state), true);
    }
  });

  test("ends when the app no longer accepts it", () => {
    const state = fail(send(asked, "Monday"), "CONVERSATION_CLOSED");
    assert.equal(state.conversationId, null);
    assert.equal(state.draft, "Monday");
  });
});

describe("loading the page", () => {
  const saved = { runId: "r1", sources: [{ position: 1, type: "GMAIL", line: "Email from Lan" }], workers: [], card: null, request: "one", reply: "first", status: "COMPLETED", stopReason: null, route: null, canContinue: false, sentAt: null, unread: false };

  test("without a conversation shows an empty one", () => {
    assert.equal(openConversation(null), newConversation);
  });

  test("shows saved messages like the ones that just arrived", () => {
    const route = { selectedPattern: "ANSWER_FROM_CONTEXT", workflow: null, reason: "The saved details answer this" };
    const arrived = receive(send(newConversation, "one"), run({ conversationId: "c1", reply: "first", route, sources: saved.sources }));
    assert.deepEqual(openConversation({ id: "c1", messages: [{ ...saved, route }] }), arrived);
  });

  test("still waits for the answer to a question", () => {
    const state = openConversation({ id: "c1", messages: [{ ...saved, stopReason: "CLARIFICATION_ASKED" }] });
    assert.equal(isAsked(state), true);
  });

  test("shows a message without a reply", () => {
    const open = { runId: "r2", sources: [], workers: [], card: null, request: "two", reply: null, status: null, stopReason: null, route: null, canContinue: false, sentAt: null, unread: false };
    const state = openConversation({ id: "c1", messages: [open, saved, { ...open, runId: "r3" }] });
    assert.deepEqual(
      state.messages.map((message) => (message.kind === "reply" ? message.label : message.kind)),
      ["user", "No reply", "user", "Done", "user", "waiting"],
    );
    assert.equal(isWaiting(state), true);
    assert.equal(isSendable(write(state, "two")), true);
  });
});

describe("an interruption", () => {
  const done: SavedMessage = { runId: "r1", sources: [], workers: [], card: null, request: "one", reply: "first", status: "COMPLETED", stopReason: null, route: null, canContinue: false, sentAt: null, unread: false };
  const cut: SavedMessage = { ...done, runId: "r2", request: "two", reply: null, status: null, canContinue: true };
  const load = (state: Conversation, ...messages: SavedMessage[]) => reduce(state, { type: "loaded", saved: { id: "c1", messages } });
  const first = receive(send(newConversation, "one"), run({ reply: "first" }));
  const unsure = fail(send(first, "two"), "NO_REPLY");
  const cutState = load(unsure, done, cut);
  const kinds = (state: Conversation) => state.messages.map((message) => message.kind);

  test("leaves the question in the conversation while the page asks what became of it", () => {
    assert.deepEqual(kinds(unsure), ["user", "reply", "user", "waiting"]);
    assert.equal(unsure.draft, "");
    assert.equal(unsure.problem, null);
    assert.equal(isWaiting(unsure), true);
    assert.equal(isWaiting(first), false);
  });

  test("offers to go on, and shows the question once", () => {
    assert.deepEqual(kinds(cutState), ["user", "reply", "user", "interrupted"]);
    assert.equal(isWaiting(cutState), false);
    assert.deepEqual(openConversation({ id: "c1", messages: [done, cut] }).messages, cutState.messages);
  });

  test("shows the answer when the app had gone on working", () => {
    const state = load(unsure, done, { ...cut, reply: "second", status: "COMPLETED", canContinue: false });
    assert.deepEqual(state.messages.map((message) => message.text), ["one", "first", "two", "second"]);
  });

  test("gives the text back when the app never got it", () => {
    const state = load(write(unsure, "three"), done);
    assert.deepEqual(kinds(state), ["user", "reply"]);
    assert.equal(state.draft, "two\nthree");
    assert.equal(state.problem, "NO_REPLY");
    assert.equal(reduce(fail(send(newConversation, "one"), "NO_REPLY"), { type: "loaded", saved: null }).draft, "one");
  });

  test("puts the answer below its own question", () => {
    const later = receive(send(cutState, "three"), run({ id: "r3", reply: "third" }));
    const working = reduce(later, { type: "resume", runId: "r2" });
    assert.equal(working.sending, true);
    assert.equal(reduce(working, { type: "resume", runId: "r2" }), working);
    const state = receive(working, run({ id: "r2", reply: "second" }));
    assert.deepEqual(state.messages.map((message) => message.text), ["one", "first", "two", "second", "three", "third"]);
    assert.equal(state.sending, false);
    assert.equal(state.resuming, null);
  });

  test("can be continued again after a problem", () => {
    const working = reduce(cutState, { type: "resume", runId: "r2" });
    assert.deepEqual(kinds(fail(working, "UNREACHABLE")), kinds(cutState));
    assert.equal(fail(working, "UNREACHABLE").problem, "UNREACHABLE");
    assert.equal(isWaiting(fail(working, "NO_REPLY")), true);
    assert.deepEqual(kinds(load(fail(working, "NO_REPLY"), done, cut)), kinds(cutState));
  });

  test("does not change another conversation", () => {
    assert.equal(reduce(unsure, { type: "loaded", saved: { id: "c2", messages: [{ ...cut, runId: "r9" }] } }), unsure);
    const anew = reduce(unsure, { type: "new" });
    assert.equal(load(anew, done, cut), anew);
  });
});

describe("messages of the app", () => {
  const answered: SavedMessage = { runId: "r1", sources: [], workers: [], card: null, request: "one", reply: "first", status: "COMPLETED", stopReason: null, route: null, canContinue: false, sentAt: null, unread: false };
  const urgent: SavedMessage = { ...answered, runId: "a1", request: null, reply: "Urgent: …", stopReason: "URGENT_EMAIL", sentAt: "2026-12-30T09:05:20Z", unread: true };
  const arrive = (state: Conversation, ...messages: ArrivedMessage[]) => reduce(state, { type: "arrived", messages });
  const own: ArrivedMessage = { conversationId: "c1", message: urgent };
  const first = receive(send(newConversation, "one"), run({ reply: "first" }));
  const texts = (state: Conversation) => state.messages.map((message) => message.text);

  test("are added at the end once, and leave the text box alone", () => {
    const state = arrive(write(first, "half a sen"), own);
    assert.deepEqual(texts(state), ["one", "first", "Urgent: …"]);
    assert.equal(state.draft, "half a sen");
    assert.deepEqual(newMessages(state), ["a1"]);
    assert.equal(arrive(state, own), state);
    assert.equal(arrive(state), state);
  });

  test("stand before a message that is on its way", () => {
    const state = arrive(send(first, "two"), own);
    assert.deepEqual(texts(state), ["one", "first", "Urgent: …", "two"]);
    assert.deepEqual(texts(receive(state, run({ id: "r2", reply: "second" }))), ["one", "first", "Urgent: …", "two", "second"]);
  });

  test("stay when that message was not delivered", () => {
    const state = fail(arrive(send(first, "two"), own), "UNREACHABLE");
    assert.deepEqual(texts(state), ["one", "first", "Urgent: …"]);
    assert.equal(state.draft, "two");
  });

  test("do not hide that the page still waits for a reply", () => {
    const open: SavedMessage = { ...answered, runId: "r2", request: "two", reply: null, status: null };
    const loaded = openConversation({ id: "c1", messages: [answered, open, urgent] });
    assert.deepEqual(loaded.messages.map((message) => message.kind), ["user", "reply", "user", "waiting", "reply"]);
    assert.equal(isWaiting(loaded), true);
  });

  test("do not count as the message that may not have arrived", () => {
    const unsure = fail(send(first, "two"), "NO_REPLY");
    const state = reduce(unsure, { type: "loaded", saved: { id: "c1", messages: [answered, urgent] } });
    assert.equal(state.draft, "two");
    assert.equal(state.problem, "NO_REPLY");
  });

  test("stay marked as new until the page is loaded again", () => {
    const unsure = arrive(fail(send(first, "two"), "NO_REPLY"), own);
    const second = { ...answered, runId: "r2", request: "two", reply: "second" };
    const saved = { id: "c1", messages: [answered, second, { ...urgent, unread: false }] };
    assert.deepEqual(newMessages(reduce(unsure, { type: "loaded", saved })), ["a1"]);
    assert.deepEqual(newMessages(openConversation(saved)), []);
  });

  test("do not close a question", () => {
    const asked = receive(send(newConversation, "Check the meeting"), question("c1"));
    assert.equal(isAsked(arrive(asked, own)), true);
  });

  test("do not disturb a new conversation, but can be opened from it", () => {
    const anew = write(reduce(first, { type: "new" }), "Something else");
    const told = arrive(anew, own);
    assert.deepEqual(told, { ...anew, elsewhere: true });
    assert.equal(arrive(told, own), told);
    const opened = reduce(told, { type: "open", saved: { id: "c1", messages: [answered, urgent] } });
    assert.deepEqual(texts(opened), ["one", "first", "Urgent: …"]);
    assert.equal(opened.draft, "Something else");
    assert.equal(opened.elsewhere, false);
    assert.equal(receive(send(told, "two"), run({ conversationId: "c2" })).elsewhere, false);
  });

  test("start the conversation when there is none yet", () => {
    const state = arrive(newConversation, own);
    assert.equal(state.conversationId, "c1");
    assert.deepEqual(texts(state), ["Urgent: …"]);
  });

  test("wait until the page knows the conversation of its first message", () => {
    const sending = send(newConversation, "one");
    assert.equal(arrive(sending, own), sending);
    assert.deepEqual(texts(arrive(receive(sending, run({ reply: "first" })), own)), ["one", "first", "Urgent: …"]);
  });

  test("of another conversation are left out", () => {
    assert.equal(arrive(first, { ...own, conversationId: "c2" }), first);
  });

  test("have a label and a time", () => {
    assert.deepEqual(replyLabel("COMPLETED", "URGENT_EMAIL"), { label: "Urgent", tone: "notice" });
    assert.deepEqual(replyLabel("PARTIAL", "HOURLY_UPDATE"), { label: "Hourly update", tone: "normal" });
    assert.deepEqual(replyLabel("COMPLETED", "WATCH_NOTICE"), { label: "Notice", tone: "notice" });
    assert.match(sentText("2026-12-30T09:05:20Z"), /^(29|30|31) Dec, \d\d:\d\d$/);
    assert.equal(sentText(null), "");
  });
});

describe("states", () => {
  test("have the labels of the contract", () => {
    const cases: [string, string | null, string][] = [
      ["COMPLETED", "CLARIFICATION_ASKED", "Question"],
      ["COMPLETED", "DECLINED", "Declined"],
      ["FAILED", "PATTERN_NOT_AVAILABLE", "Not available yet"],
      ["COMPLETED", null, "Done"],
      ["PARTIAL", "SOURCE_FAILED", "Partly done"],
      ["LIMIT_REACHED", "MAX_TURNS", "Limit reached"],
      ["WAITING_APPROVAL", null, "Waiting for approval"],
      ["FAILED", "MODEL_FAILED", "Failed"],
      ["RUNNING", null, "RUNNING"],
      ["LIMIT_REACHED", "STEP_LIMIT", "Stopped: too many steps"],
      ["LIMIT_REACHED", "TOKEN_LIMIT", "Stopped: too much to read"],
      ["LIMIT_REACHED", "COST_LIMIT", "Stopped: too expensive"],
      ["LIMIT_REACHED", "OUT_OF_TIME", "Stopped: took too long"],
      ["LIMIT_REACHED", "NO_PROGRESS", "Stopped: found nothing new"],
      ["PARTIAL", "SOURCE_MISSING", "Partly answered"],
      ["PARTIAL", "SOURCE_CUT", "Email only partly read"],
      ["FAILED", "NO_DECISION", "Not understood"],
      ["FAILED", "STAGE_FAILED", "One step failed"],
      ["FAILED", "INTERRUPTED", "Interrupted"],
      ["FAILED", "CANNOT_CONTINUE", "Cannot continue"],
      ["PARTIAL", "WORKER_FAILED", "One helper failed"],
      ["FAILED", "WORKER_FAILED", "Both helpers failed"],
      ["PARTIAL", "WORKER_LIMIT", "A helper did not finish"],
      ["PARTIAL", "NOT_COMPARED", "Not compared"],
    ];
    for (const [status, stopReason, label] of cases) {
      assert.equal(replyLabel(status, stopReason).label, label);
    }
    assert.equal(new Set(cases.map((row) => row[2])).size, cases.length);
    // Both ask the user, so they look the same
    assert.deepEqual(replyLabel("COMPLETED", "HANDED_OVER"), replyLabel("COMPLETED", "CLARIFICATION_ASKED"));
  });

  test("show only real failures as errors", () => {
    assert.equal(replyLabel("FAILED", "MODEL_FAILED").tone, "error");
    assert.notEqual(replyLabel("FAILED", "PATTERN_NOT_AVAILABLE").tone, "error");
  });
});

describe("cards", () => {
  const card = (id: string, state: CardState = "WAITING"): Card => ({
    id,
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
  const reply = (id: string) => run({ status: "WAITING_APPROVAL", stopReason: "APPROVAL_REQUIRED", reply: "Please check it.", card: card(id) });
  const shown = (state: Conversation) => state.messages.flatMap((message) => (message.kind === "reply" ? [[message.label, message.card?.state]] : []));

  test("wait below their message and show their result there", () => {
    const state = receive(send(newConversation, "Reply to Lan"), reply("a1"));
    assert.deepEqual(shown(state), [["Waiting for approval", "WAITING"]]);
    const sent = reduce(state, { type: "card", card: card("a1", "SENT") });
    assert.deepEqual(shown(sent), [["Sent", "SENT"]]);
    assert.equal(sent.messages[1].text, "Sent to lan@example.com.");
  });

  test("stay open while the user asks something else", () => {
    const state = receive(send(receive(send(newConversation, "Reply to Lan"), reply("a1")), "My daily brief"), run());
    assert.deepEqual(shown(state), [["Waiting for approval", "WAITING"], ["Done", undefined]]);
  });

  test("are replaced by a newer one, unless they were decided", () => {
    const first = receive(send(newConversation, "Reply to Lan"), reply("a1"));
    assert.deepEqual(shown(receive(send(first, "Shorter"), reply("a2"))), [["Replaced", "REPLACED"], ["Waiting for approval", "WAITING"]]);
    const sent = reduce(first, { type: "card", card: card("a1", "SENT") });
    assert.equal(shown(receive(send(sent, "Another"), reply("a2")))[0][0], "Sent");
  });

  test("with events replace only those of an earlier brief, and never an email", () => {
    const events = (id: string, fromBrief: boolean) => ({ ...reply(id), card: { ...card(id), kind: "EVENTS" as const, fromBrief } });
    const states = (...runs: ReturnType<typeof reply>[]) =>
      runs.reduce((state, one) => receive(send(state, "Next"), one), newConversation).messages.flatMap((message) => (message.kind === "reply" ? [message.card?.state] : []));
    assert.deepEqual(states(events("a1", true), events("a2", true)), ["REPLACED", "WAITING"]);
    assert.deepEqual(states(events("a1", false), reply("a2"), events("a3", true), events("a4", false)), Array(4).fill("WAITING"));
  });

  test("with corrected events replace only the card that they name", () => {
    const events = (id: string, replaces: string | null) => ({ ...reply(id), card: { ...card(id), kind: "EVENTS" as const, replaces } });
    const state = [events("a1", null), events("a2", null), events("a3", "a1")].reduce(
      (now, one) => receive(send(now, "Next"), one),
      newConversation,
    );
    assert.deepEqual(shown(state).map(([, end]) => end), ["REPLACED", "WAITING", "WAITING"]);
    assert.match(state.messages[1].text, /^A corrected card took the place/);
  });

  test("below a brief leave its text and add what became of the events", () => {
    const brief = { ...card("a1"), kind: "EVENTS" as const, fromBrief: true };
    const state = receive(send(newConversation, "My daily brief"), { ...reply("a1"), reply: "Today: nothing.", card: brief });
    const denied = reduce(state, { type: "card", card: { ...brief, state: "DENIED" } });
    assert.equal(denied.messages[1].text, "Today: nothing.\n\nYou denied the card, so your calendar was not changed.");
  });

  test("make the page ask again while nobody knows whether the email was sent", () => {
    const state = receive(send(newConversation, "Reply to Lan"), reply("a1"));
    assert.equal(isWaiting(state), false);
    assert.equal(isWaiting(reduce(state, { type: "card", card: card("a1", "SENDING") })), true);
  });
});

describe("helpers of a review", () => {
  const email: Worker = { name: "EMAIL", status: "COMPLETED", reason: null, read: 12, findings: 4, seconds: 9 };
  const calendar: Worker = { name: "CALENDAR", status: "FAILED", reason: "OUT_OF_TIME", read: 0, findings: 0, seconds: 60 };

  test("have one line each", () => {
    assert.equal(workerText(email), "Email helper: 12 emails read, 4 findings, 9 s");
    assert.equal(workerText(calendar), "Calendar helper: failed, it took too long");
    assert.equal(
      workerText({ ...calendar, status: "LIMIT_REACHED", reason: "TOKEN_LIMIT", read: 1, findings: 1 }),
      "Calendar helper: 1 event read, 1 finding, 60 s, did not finish, there was too much to read",
    );
    assert.equal(workerText({ ...calendar, reason: "NEW_REASON" }), "Calendar helper: failed, for an unknown reason");
  });

  test("are shown below a new and a loaded answer, and for no other one", () => {
    const helpers = (state: Conversation) => state.messages.flatMap((message) => (message.kind === "reply" ? message.helpers : []));
    assert.equal(helpers(receive(send(newConversation, "one"), run({ workers: [email, calendar] }))).length, 2);
    assert.deepEqual(helpers(receive(send(newConversation, "one"), run())), []);
    const saved = { runId: "r1", sources: [], workers: [email], card: null, request: "one", reply: "first", status: "COMPLETED", stopReason: null, route: null, canContinue: false, sentAt: null, unread: false };
    assert.deepEqual(helpers(openConversation({ id: "c1", messages: [saved] })), [workerText(email)]);
  });
});

describe("problems", () => {
  test("give the text back and remove the message that was not delivered", () => {
    const state = fail(send(receive(send(newConversation, "one"), run()), "two"), "UNREACHABLE");
    assert.equal(state.draft, "two");
    assert.equal(state.messages.length, 2);
    assert.equal(state.sending, false);
    assert.equal(state.problem, "UNREACHABLE");
  });

  test("keep what was written while waiting", () => {
    const state = fail(write(send(newConversation, "one"), "two"), "UNREACHABLE");
    assert.equal(state.draft, "one\ntwo");
  });

  test("disappear when the user sends again", () => {
    const state = reduce(fail(send(newConversation, "one"), "UNREACHABLE"), { type: "send" });
    assert.equal(state.problem, null);
    assert.equal(state.sending, true);
  });

  test("each have their own text", () => {
    const texts = Object.values(PROBLEMS);
    assert.equal(texts.length, 6);
    assert.equal(new Set(texts).size, 6);
  });

  test("come from the answer of the backend", () => {
    assert.equal(problemFrom(401, undefined), "SIGNED_OUT");
    assert.equal(problemFrom(400, "INVALID_REQUEST"), "NOT_ACCEPTED");
    assert.equal(problemFrom(400, "INVALID_CONVERSATION"), "CONVERSATION_CLOSED");
    for (const status of [400, 403, 404, 500, 503]) {
      assert.equal(problemFrom(status, undefined), "BACKEND_FAILED");
    }
  });
});
