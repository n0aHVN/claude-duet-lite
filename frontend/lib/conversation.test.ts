import assert from "node:assert/strict";
import { describe, test } from "node:test";
import {
  charactersOver,
  type Conversation,
  isSendable,
  newConversation,
  pathText,
  type ProblemCode,
  problemFrom,
  PROBLEMS,
  reduce,
  replyLabel,
  type RunReply,
} from "./conversation.ts";

const run = (changes: Partial<RunReply> = {}): RunReply => ({
  id: "run-1",
  status: "COMPLETED",
  stopReason: null,
  reply: "Here is the answer.",
  route: { selectedPattern: "SINGLE_AGENT", workflow: null, reason: "The next step depends on what is found" },
  ...changes,
});
const question = (id: string) => run({ id, stopReason: "CLARIFICATION_ASKED", reply: "Which meeting?" });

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
    let state = receive(send(newConversation, "one"), run({ id: "a", reply: "first" }));
    state = receive(send(state, "two"), run({ id: "b", reply: "second" }));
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
    const texts = ["WORKFLOW", "SINGLE_AGENT", "MULTI_AGENT", "DIRECT_TOOL", "CLARIFY", "DENY"].map((selectedPattern) =>
      pathText({ selectedPattern, workflow: null, reason: "" }),
    );
    assert.deepEqual(texts, ["Workflow", "Single agent", "Multi-agent", "Direct lookup", "Ask back", "Decline"]);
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

describe("open question", () => {
  const asked = receive(send(newConversation, "Check the meeting"), question("q1"));

  test("stays open while the answer is on its way and closes with the reply", () => {
    assert.equal(asked.openQuestionId, "q1");
    const answering = send(asked, "Monday");
    assert.equal(answering.openQuestionId, "q1");
    assert.equal(receive(answering, run()).openQuestionId, null);
  });

  test("is replaced by the next question", () => {
    assert.equal(receive(send(asked, "Monday"), question("q2")).openQuestionId, "q2");
  });

  test("can be left, which keeps the messages and the text", () => {
    const left = reduce(write(asked, "Something else"), { type: "leaveQuestion" });
    assert.equal(left.openQuestionId, null);
    assert.equal(left.draft, "Something else");
    assert.equal(left.messages, asked.messages);
  });

  test("cannot be left while the answer is on its way", () => {
    const answering = send(asked, "Monday");
    assert.equal(reduce(answering, { type: "leaveQuestion" }), answering);
  });

  test("stays open when the answer was not delivered", () => {
    for (const code of ["UNREACHABLE", "SIGNED_OUT", "NO_REPLY", "NOT_ACCEPTED", "BACKEND_FAILED"] as const) {
      assert.equal(fail(send(asked, "Monday"), code).openQuestionId, "q1");
    }
  });

  test("closes when the app no longer accepts it", () => {
    const state = fail(send(asked, "Monday"), "QUESTION_CLOSED");
    assert.equal(state.openQuestionId, null);
    assert.equal(state.draft, "Monday");
  });

  test("is only opened by a question", () => {
    for (const stopReason of [null, "DECLINED", "PATTERN_NOT_AVAILABLE", "MODEL_FAILED"]) {
      assert.equal(receive(send(newConversation, "hi"), run({ stopReason })).openQuestionId, null);
    }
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
    ];
    for (const [status, stopReason, label] of cases) {
      assert.equal(replyLabel(status, stopReason).label, label);
    }
    assert.equal(new Set(cases.map((row) => row[2])).size, cases.length);
  });

  test("show only real failures as errors", () => {
    assert.equal(replyLabel("FAILED", "MODEL_FAILED").tone, "error");
    assert.notEqual(replyLabel("FAILED", "PATTERN_NOT_AVAILABLE").tone, "error");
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
    const state = fail(write(send(newConversation, "one"), "two"), "NO_REPLY");
    assert.equal(state.draft, "one\ntwo");
  });

  test("disappear when the user sends again", () => {
    const state = reduce(fail(send(newConversation, "one"), "NO_REPLY"), { type: "send" });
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
    assert.equal(problemFrom(400, "INVALID_PREVIOUS_RUN"), "QUESTION_CLOSED");
    for (const status of [400, 403, 404, 500, 503]) {
      assert.equal(problemFrom(status, undefined), "BACKEND_FAILED");
    }
  });
});
