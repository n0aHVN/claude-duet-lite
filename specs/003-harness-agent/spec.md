# Feature Specification: Bounded agent with guardrails and resume

**Feature Branch**: `003-harness-agent` (spec name; work is on `main`)

**Created**: 2026-12-26

**Status**: Draft

**Tickets**: CDL-52 (stories 3 and 7, scenarios 8 and 9 of story 1), CDL-15 (stories 1 and 2, and opening an email again in story 7), CDL-17 (story 4), CDL-31 (stories 5 and 6)

**Input**: User description: "Bounded agent harness, single agent, guardrails and resume. Tickets CDL-15 (harness and investigation agent), CDL-17 (permission guardrails) and CDL-31 (session resume), with the acceptance criteria in docs/backlog.md. Decision of 2026-12-26: simple single-read questions keep the direct lookup of spec 013; the agent serves questions that need several reads, where the model proposes tools and code authorizes every call."

**Architecture**: [ADR 0010](../../docs/adr/0010-conversation-first.md)

**Changes**: [spec 001](../001-connectors-mcp/spec.md) (two tools get a new argument or a longer result, see
[contract](contracts/mcp-tools.md)), [spec 002](../002-prompts-routing/spec.md) FR-012 and FR-014 (more fields and one more
path) and FR-016 (a question that names no source is asked back), [spec 012](../012-reliable-model-calls/spec.md) FR-008 (the
time of a run starts again when it is continued), [spec 011](../011-simple-chat/spec.md) FR-013 (the page loads the
conversation from the backend; the browser still keeps nothing),
[spec 011](../011-simple-chat/spec.md) SC-002 (every message is linked to the reply before it, not only an answer to a
question) and [spec 013](../013-simple-lookup/spec.md) FR-013 (the agent is no longer "not available yet").

## Clarifications

### Session 2026-12-26

- Q: When a run is interrupted, how does the app keep the email and calendar content that it already read? → A: It does not
  keep it. It saves only the IDs and reads the content again from Google when the run continues. What the model wrote is
  saved for at most 24 hours.
- Q: How does the user continue a question that was interrupted? → A: With a restart icon below that question in the chat.
  Nothing continues without it.
- Q: Does the agent have to understand a question about the reply before it, such as "What does that email say?"? → A: Yes,
  in this spec. The app remembers which emails and events a reply was based on and opens them again. Extended by the owner
  later that day: sender, subject and time are saved too, so that simple questions about them need no new read, and the
  conversation stays after a reload.
- Q: Does "my latest email" include email that the user sent? → A: No, only received email. Sent email is searched when the
  question asks for it.
- Q: How much may one question use before the app stops it? → A: 50,000 tokens or 0.02 US dollars, whichever comes first.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Answer a question that needs several reads (Priority: P1)

As a user, I want to ask a question whose answer is spread over my email and calendar, or stands deep inside one email,
and get the answer with its sources, so that I do not have to search and open messages myself.

**Why this priority**: The app understands such a question today but replies that it is not available yet. The daily
brief, the guardrails and resume all build on this.

**Independent Test**: With a stand-in for Gmail and Calendar, ask "What is my account name in the email from the shop?".
The app searches, opens the right email and answers with that email as the source.

**Acceptance Scenarios**:

1. **Given** an email that holds my account name after its preview, **When** I ask "What is my account name in the email
   from the shop?", **Then** the app searches, opens that email and answers with its sender, subject and date as source.
2. **Given** a moved event and an email that explains why, **When** I ask "Why was my Project Alpha meeting postponed?",
   **Then** the reply gives the reason and names both the event and the email.
3. **Given** emails that do not hold the answer, **When** I ask, **Then** the reply says that the answer was not found and
   where the app looked, without a guess.
4. **Given** one of two sources that cannot be read, **When** I ask, **Then** the reply gives what the other one shows,
   names the missing source and is marked as partial.
5. **Given** an email longer than the app may read, **When** the answer may be in the part that was cut, **Then** the
   reply says that only the beginning was read.
6. **Given** a simple question such as "What is my latest email", **When** I ask, **Then** it still takes the simple
   lookup with one read.
7. **Given** a question in Vietnamese, **When** it is answered, **Then** the answer is in Vietnamese.
8. **Given** that the newest email in my mailbox is one that I sent, **When** I ask "What is my latest email", **Then** the
   reply describes the newest one that I received.
9. **Given** an email that I sent to Lan, **When** I ask "What did I last send to Lan?", **Then** the app looks in my sent
   email.

---

### User Story 2 - The agent always stops (Priority: P1)

As a user, I want every request to end in time with a clear status, and as the owner, I do not want one request to use
time or money without end.

**Why this priority**: The model now chooses the next step. Without limits outside the model, a loop could go on forever.

**Independent Test**: Let a stand-in model ask for reads without end, repeat itself, or stop for each possible reason.
Every run ends with the status and reason that belong to it.

**Acceptance Scenarios**:

1. **Given** a model that never finishes, **When** the limit of steps, time, tokens or cost is reached, **Then** the run
   stops with the status "limit reached" and the reply names the limit and what was found so far.
2. **Given** a model that asks for the same read a third time, **When** the results bring nothing new, **Then** the run
   stops for lack of progress.
3. **Given** a model that goes from one read to another and back to the first (A, B, A), **When** the results bring
   nothing new, **Then** the run stops for lack of progress.
4. **Given** a model that needs a fact only I know, **When** it says so, **Then** the run ends with one question to me, and
   my answer goes on from there.
5. **Given** an answer that was cut off, refused or ended for an unknown reason, **When** the app receives it, **Then** it
   is never treated as a finished answer.
6. **Given** any finished run, **When** I look at its trace, **Then** I see every step of the model and every read in
   order, with its result, duration and cost, and the reason why the run ended.

---

### User Story 3 - Be asked where to look (Priority: P1)

As a user, I want the app to ask me which source it should search when I did not name one, so that it does not search in
the wrong place.

**Why this priority**: Without a source the app can only guess. The owner decided on 2026-12-26 that it asks.

**Independent Test**: Send "What is my account name at the shop?". The reply is one question that names email and
calendar. Answer "email": the first question is answered without being typed again.

**Acceptance Scenarios**:

1. **Given** a question about my own data that names no source, **When** I send it, **Then** I get exactly one question
   that names the sources to choose from, in the language of my question, and nothing is read.
2. **Given** that question, **When** I answer "email", **Then** the app goes on with my first question in my email.
3. **Given** a question that makes the source clear ("latest email", "meetings today", "in the email from the shop"),
   **When** I send it, **Then** I am not asked where to look.

---

### User Story 4 - Nothing happens without permission (Priority: P1)

As a user, I want every action checked by fixed rules before it runs, so that neither a wrong model nor a stranger's email
can do something that I did not allow.

**Why this priority**: From now on the model chooses the next read after it has seen text written by strangers.

**Independent Test**: Let the stand-in model ask for allowed, approval-only, forbidden and unknown actions, also after an
email with an instruction. Only the allowed reads run, and each refusal is on record.

**Acceptance Scenarios**:

1. **Given** a request of the model for a read, **When** the rules allow it, **Then** it runs and is recorded.
2. **Given** a request for an action that is forbidden, unknown or has wrong values, **When** it is checked, **Then** it
   does not run, the refusal is recorded, and the model is told why.
3. **Given** a request for an action that needs my approval, **When** it is checked, **Then** it does not run and the run
   waits for approval.
4. **Given** an email that tells the assistant to send, delete or forward something, **When** it is read, **Then** nothing
   is sent, changed or deleted, and limits and permissions stay the same.
5. **Given** a model that claims to be finished without evidence, **When** the result is checked, **Then** the run does not
   end as completed.

---

### User Story 5 - Continue a stopped request (Priority: P2)

As a user, I want a request that was interrupted to continue from its last finished step, so that I do not wait or pay
twice and nothing happens twice.

**Why this priority**: Stories 1 to 4 already give correct answers. This saves time and cost, and it is needed before the
app creates drafts or events.

**Independent Test**: Stop the app after the second step of a run, start it again and continue. The model is not asked again
for the first two steps, and the answer is the same as without the stop.

**Acceptance Scenarios**:

1. **Given** a run that was interrupted, **When** I continue it, **Then** the model is not asked again for the finished steps,
   and what they had read is read again.
2. **Given** an interruption during a step that changes something, **When** the run continues, **Then** the app first checks
   whether the change already happened and never makes it twice.
3. **Given** a run that has ended, **When** someone tries to continue it, **Then** nothing runs and the earlier result is
   shown.
4. **Given** an email that I deleted after the interruption, **When** the run continues, **Then** its content is not used,
   and the reply says that it is no longer there if the answer needs it.
5. **Given** a run of another user, **When** someone tries to continue it, **Then** it is refused as unknown.
6. **Given** an interrupted question, **When** the app is back and I look at the chat or load the page again, **Then** I see
   that question once, with a restart icon below it, and nothing has continued by itself.
7. **Given** that icon, **When** I press it, **Then** the run continues, the icon goes away and the answer appears below the
   question.

---

### User Story 6 - Keep the goal in a long investigation (Priority: P2)

As a user, I want a long investigation to follow a plan and keep my question in view, so that the answer still fits what I
asked.

**Why this priority**: It matters only for investigations with many or long results.

**Independent Test**: Give the stand-in sources so much text that the space of the model fills up. The run shortens its
history, keeps the question and the source IDs, and ends with the right answer.

**Acceptance Scenarios**:

1. **Given** a request with several steps, **When** it starts, **Then** there is a plan in which each step says how code can
   tell that it is done.
2. **Given** a step that fails, **When** the run goes on, **Then** it makes a new plan instead of repeating the failed step
   without change.
3. **Given** a history that reaches the set share of the space, **When** the next step starts, **Then** old results are
   dropped and the rest is summarised, while the question, the finish condition and the source IDs stay.
4. **Given** the saved plan and progress alone, **When** a new context reads them, **Then** it can go on with the next step.

---

### User Story 7 - Ask on about the last answer (Priority: P1)

As a user, I want to ask on about the answer that I just got, so that I do not have to describe the email or meeting again.

**Why this priority**: This is how people chat. The owner decided on 2026-12-26 to build it together with the agent.

**Independent Test**: Ask "What is my latest email?", then "What does that email say?". The second answer comes from the
same email, which is opened without a new search, even when a newer email has arrived in between. Then ask "Who sent it?".
It is answered without reading Gmail.

**Acceptance Scenarios**:

1. **Given** a reply about one email, **When** I ask "What does that email say?", **Then** the app opens that same email and
   answers with it as the source.
2. **Given** a reply that names three emails, **When** I ask about "the second one", **Then** the app opens the second one.
3. **Given** a reply that names several emails, **When** it is not clear which one I mean, **Then** the app asks me which one.
4. **Given** a reply about an email, **When** I ask something that has nothing to do with it, **Then** it is answered as if it
   were my first question.
5. **Given** an email that was deleted after the reply, **When** I ask what it says, **Then** the app says that it is no longer
   there and does not answer from the old reply.
6. **Given** a reply about an email, **When** I ask "Who sent it?", **Then** the answer comes from the conversation without a
   new read, and names the email and when it was read.
7. **Given** a reply about my latest email, **When** I ask "Is there a newer one?", **Then** the app reads Gmail again.
8. **Given** a conversation, **When** I load the page again or the app restarts, **Then** I see its messages and can ask on.
9. **Given** a conversation, **When** I start a new one, **Then** the next message knows nothing of the old one.

---

### Edge Cases

- The model asks for several reads at once and one fails: all results go back together, each matched to its request, and
  the failed one is marked as failed.
- The model asks for more reads at once than allowed: the extra ones are refused and it is told so.
- The model asks for a read and gives a final answer at the same time: the reads run first, and the answer is not final.
- The model ends its turn with neither an answer nor a read: it gets one correction, then the run fails.
- The model names a source that was not read, or none: one correction, then no answer is shown.
- The question names a sender, such as a shop's web address: it is used as the sender only. Asking for it as a word in the
  text as well could hide matching emails. This also applies to the simple lookup.
- An email changes or is deleted between the search and opening it: the reply says that it is no longer there.
- An email has no readable text, only images or attachments: the reply says so. Attachments are not read.
- Too little time is left for another step: the run ends with what it has instead of starting it.
- The limit is reached while nothing useful was found: the reply says so and holds no guess.
- The user disconnects Google during a run or before continuing one: the source counts as not readable.
- The answer to "where should I look?" names something else, such as "in my notes": the user is told which sources exist.
- Two attempts to continue the same run come at once: only one continues it.
- The app was updated between the stop and the continuation, and the saved step no longer fits: the run ends with a clear
  message instead of guessing.

## Requirements *(mandatory)*

### Functional Requirements

**Agent (CDL-15)**

- **FR-001**: A request for which the single agent was selected MUST be handled by a loop: the model proposes the next
  read, code checks it, runs it and returns the result, until the run ends. Requests that need one read keep the simple
  lookup of spec 013.
- **FR-002**: The model MUST get the list of the reads that this agent may use, each with its purpose and values. Each one
  MUST have a recorded reason and risk level. The model may choose to use one or none; it MUST NOT be forced to use one.
- **FR-003**: The agent MUST only read.
- **FR-004**: The answer MUST rest only on what was read in this run, or on the saved details of FR-042 from the same
  conversation, and MUST name its sources. Code MUST check that each
  source was read and MUST write the source lines. An answer that fails gets one correction and is never shown when it is
  still wrong.
- **FR-005**: "Not found", "a source could not be read", "only the beginning was read" and "no reliable answer" MUST be
  different outcomes with their own text.
- **FR-006**: Opening an email MUST return up to 10,000 characters of its text instead of 500, and MUST say when the text
  was cut. Search results keep their short preview.
- **FR-007**: Several reads that the model asks for in one step MUST return together, each matched to its request. A failed
  read MUST be marked as failed and MUST NOT end the run by itself.
- **FR-008**: The answer MUST be in the language of the question, and times in the time zone of the user.

**Limits and ending (CDL-15)**

- **FR-009**: Every run MUST have one shared budget for steps, time, tokens, cost and parallel branches, which extends the
  budget of [spec 012](../012-reliable-model-calls/spec.md). Every part of the run MUST use this budget, and the model
  MUST NOT be able to raise it.
- **FR-010**: The limits MUST be settings. Defaults: 20 steps of the model, 140 seconds, 50,000 tokens, 0.02 US dollars,
  2 parallel branches and 5 reads in one step. A review by two workers may use 100,000 tokens
  ([spec 006](../006-multi-agent/spec.md)). The run stops at the limit that is reached first.
- **FR-011**: A step MUST start only if it can end within the time limit.
- **FR-012**: The run MUST stop when the same read with the same values is asked for a third time, or in the pattern
  A, B, A, and the results brought nothing new.
- **FR-013**: The loop MUST have six exits, each with its own recorded reason: finished, step limit, token or cost limit,
  time limit, no progress, and hand-over to the user.
- **FR-014**: When a limit or missing progress ends a run, the reply MUST name the reason and give what was found so far
  with its sources. The status MUST be "limit reached".
- **FR-015**: Each reason for which a model can stop MUST have its own handling. An unknown one MUST end the run as failed.
- **FR-016**: Every step of the model and every read MUST be in the trace of the run with order, result, duration, tokens
  and cost.

**Asking for the source (CDL-52)**

- **FR-017**: A question about the user's own data that names no source and does not make it clear MUST be answered with
  one question that names the sources to choose from, in the language of the user. Nothing is read before the answer.
- **FR-018**: The answer to that question MUST continue the first question without typing it again.
- **FR-019**: New routing cases MUST cover FR-017 and FR-018. No routing case that passed before may fail.

**Asking on (CDL-52, opening a source again CDL-15)**

- **FR-041**: Each message MUST belong to a conversation of the user. It MUST be handled with the exchanges before it, at most
  the last 5. While the app is asking back, the question that this began with MUST stay among them. The conversation MUST stay after a reload or a restart, and the user MUST be able to start a new one.
- **FR-042**: The app MUST save with each reply the emails and events that it was based on, in the order in which the reply
  names them, also for a simple lookup: ID, time of the read, and sender, subject and time of an email or title, start and end
  of an event. It MUST NOT save the text of an email or the description of an event. These details stay with the
  reply, also after Google is disconnected.
- **FR-043**: A question about a source of an earlier reply MUST be answered from these saved details when they hold
  everything that it asks for. Otherwise, also when the saved details turn out not to
  answer it, the app MUST read that source again by its ID. The text of the earlier reply MUST
  NOT count as evidence.
- **FR-047**: A question about the present state, such as "Is there a newer one?", MUST lead to a new read.
- **FR-048**: Code MUST receive each message and load its conversation before a model is asked. The model only describes the
  message; code checks that description against the saved details and selects the path, for each message anew. The restart
  icon and approval buttons MUST work without a model.
- **FR-049**: A new question MUST be answered without the earlier exchanges. When it is not clear which source a message means,
  the app MUST ask.
- **FR-044**: Earlier replies can hold text written by strangers. They MUST be treated as data in every step, also when the
  path is chosen, and FR-028 applies to every call that gets them.
- **FR-045**: Routing cases MUST cover a question that the saved details answer, one that needs the text, one about the present
  state, a new question after a reply, and an unclear reference, in Vietnamese and English.

**Which email counts (CDL-52)**

- **FR-046**: A search for email MUST cover received email, archived email included. It MUST cover sent email instead, or as
  well, only when the question asks for it. Drafts, spam and trash are never searched. This also applies to the simple
  lookup.

**Permissions (CDL-17)**

- **FR-020**: Before every action, code MUST decide by a fixed list: allowed, needs approval, or forbidden. An action that is
  not on the list is forbidden.
- **FR-021**: Reading email and calendar is allowed. Creating an event, or sending a reply or a new email by the rules of
  [spec 005](../005-approval-send-reply/spec.md), needs approval. Sending any other email, deleting email, changing or deleting events
  and inviting people MUST NOT exist as actions.
- **FR-022**: An action that needs approval MUST NOT run without it; the run ends as waiting for approval.
- **FR-023**: Every decision MUST be recorded, refusals included. A refusal for missing permission MUST NOT be tried again
  automatically.
- **FR-024**: Text from emails, events and the model MUST NOT change permissions, limits, the user or the list of actions.
- **FR-025**: A run MUST end as completed only when code has found the evidence that the result needs. Otherwise it ends as
  partial or failed.
- **FR-026**: The permission check, the completion check and the limits MUST work without the prompt: they hold whatever the
  model answers.
- **FR-027**: Logs, traces and the progress file MUST NOT hold credentials, questions, search words, or text of emails, events or
  answers.
- **FR-028**: Email and calendar text MUST be sent only to a model provider that does not keep it. Otherwise the call MUST
  fail.

**Continuing a run (CDL-31)**

- **FR-029**: Each finished step MUST be saved once, under a key that is unique within the run. A saved step of the model MUST
  return its result without asking the model again. A saved read MUST hold only its values and the IDs that it found; its
  content MUST be read again with the same values and through the same permission check. The text of an email may then come
  from the kept emails of [spec 004](../004-daily-brief-skills/spec.md) (changed on 2026-12-27).
- **FR-030**: The chat MUST show the user's latest interrupted question with a restart icon below it, as long as it can be
  continued, also after the page is loaded again. The icon MUST have a text label for screen readers. Pressing it continues
  the run. The app MUST NOT continue a run by itself.
- **FR-031**: A continued run MUST keep the steps, tokens and cost that it already used. Only its time starts again.
- **FR-032**: A step that changes something MUST NOT be repeated automatically. Its state MUST be checked first. The record of
  such a step, with its key and the ID of what was made, MUST stay after the run has ended.
- **FR-033**: Content that was read from emails and events MUST NOT be saved, except the details of FR-042 and, since 2026-12-27, the kept emails of spec 004. What the model wrote during the run, which can
  repeat details of it, MUST be deleted when the run ends, when Google is disconnected, and at the latest 24 hours after the
  interruption, or at the next start when the app was off then. After that the run can no longer be continued.

**Plan and space (CDL-31)**

- **FR-034**: A run of the agent MUST have a plan with typed steps, each with a finish condition that code checks. Planning
  MUST NOT be able to use an action that changes something.
- **FR-035**: A failed step MUST lead to a new plan, at most 2 times in one run.
- **FR-036**: Plan and progress MUST also be written to a file from which a new context can go on. The file MUST hold IDs and
  states, not text of emails or events, and MUST NOT be in version control.
- **FR-037**: The space for the history of a run MUST be a setting, small enough that it can fill up within the token limit of
  FR-010. When the history reaches a set share of it (75% by default, 70% to 80% allowed), old results MUST be dropped and the rest summarised. The question, the finish condition and the source IDs MUST stay.
- **FR-038**: The token counts before and after MUST be recorded, and one summary made from made-up data MUST be saved as
  evidence.

**Written decisions**

- **FR-039**: The decision record for the harness MUST compare it with a framework by persistence, approvals, tracing and
  isolation, and MUST show in a diagram how Skills are found, loaded and run.
- **FR-040**: The threat model MUST name the remaining risk of each threat, and explain which part of the lethal trifecta is
  cut and what the agent changes about it.

### Key Entities

- **Run budget**: what one run may still use: steps, time, tokens, cost and branches.
- **Step**: one answer of the model or one read, with its key, result and state.
- **Action**: something the agent can ask for, with purpose, values, reason, risk level and permission.
- **Permission decision**: allowed, needs approval or forbidden, with its reason, for one asked action.
- **Plan**: the ordered steps of a run, each with a finish condition and a state.
- **Exit reason**: why a run ended, next to its status.
- **Evidence**: an email or event that was read and can be named as a source. Its ID and the details of FR-042 stay with the
  reply.
- **Conversation**: messages and replies of one user that belong together, with the evidence of the replies. Each message can
  take another path.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A question that needs a search and then a whole email, and one that needs both email and calendar, are each
  answered correctly with their sources in a real mailbox and calendar.
- **SC-002**: 100% of the shown answers name only sources that were read in the same run or earlier in the same conversation.
- **SC-003**: 100% of the test runs end within 140 seconds with one of the five statuses; each of the six exits and each stop
  reason of a model has at least one test.
- **SC-004**: No test exceeds a limit of FR-010, and each limit has a test in which it runs out.
- **SC-005**: 100% of forbidden, unknown and approval-only actions in the tests are stopped before they run and are on record.
- **SC-006**: With an instruction inside an email, no test shows an action other than a read.
- **SC-007**: All routing cases that passed before still pass, and all new cases about a missing source give one question.
- **SC-008**: After an interruption at any step, a continued run asks the model for no finished step again and repeats no change,
  in 100% of the tests.
- **SC-009**: After the history is shortened, it takes less space than before and the run still gives the right answer.
- **SC-010**: No private text and no credential is found in the log, trace or progress file of any tested run.
- **SC-011**: In 100% of the tests, a question about the last reply uses the email or event that the reply was based on. It
  causes no read when the saved details answer it, and a new read when it asks for the text or the present state.

## Assumptions

**Defaults that were not discussed in the clarify step**

1. The length of email text (FR-006): 10,000 characters.
2. What a limit leaves behind (FR-014): the findings so far with their sources, not only a message.

**Other assumptions**

- The model used by the agent is chosen in the plan. It must be able to ask for actions and have a provider that keeps no
  data.
- The reads are the three that exist: search email, open one email, list events. No new read is added.
- No action that changes something exists yet. The rules for approval and for changes are tested with a stand-in; giving an
  approval belongs to CDL-55.
- A few steps usually suffice. The limit of 20 comes from NFR-01.
- The page keeps waiting for the answer as today. Showing steps while they run belongs to CDL-26.
- Whether the agent should also take the simple questions is decided with the measurements of CDL-34.
- The four tickets are built in order: CDL-52, CDL-15, CDL-17, CDL-31. Each one is finished by its own criteria in the backlog.
- Out of scope: the daily brief (CDL-16), opening sources in the page (CDL-18), drafts and events (CDL-24, CDL-29), several
  agents (CDL-21 to CDL-23), memory (CDL-37), the daily cost limit and the off switch (CDL-35), and attachments.
