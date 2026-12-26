# Feature Specification: Simple lookup

**Feature Branch**: `013-simple-lookup` (spec name; work is on `main`)

**Created**: 2026-12-25

**Status**: Draft

**Tickets**: CDL-44 (US-12)

**Input**: User description: "A question that needs one read of one source ('What is my latest email', 'Which meetings do I have today?') is answered from the user's real Gmail or Calendar with exactly one tool call, without an agent loop."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Get a quick answer from my mail or calendar (Priority: P1)

As a user, I want to ask one simple question about my email or calendar and get the answer with its source, so that I do
not have to open Gmail or Calendar.

**Why this priority**: The app already understands such a question, but answers that it is not available yet. This is the
first time that the chat uses the user's real data.

**Independent Test**: Ask "What is my latest email" against a stand-in for Gmail. The reply names the right email, and
Gmail was searched exactly once.

**Acceptance Scenarios**:

1. **Given** a connected mailbox, **When** I ask "What is my latest email", **Then** the reply describes the newest email
   and shows its sender, subject and date as the source.
2. **Given** a connected calendar, **When** I ask "Which meetings do I have today?", **Then** the reply lists the events
   of today in my time zone, each with its source.
3. **Given** a question in Vietnamese, **When** it is answered, **Then** the answer is in Vietnamese.
4. **Given** a question that the app asked back about, **When** I answer it, **Then** the lookup uses the whole
   conversation and not only my last message.
5. **Given** more matching entries than one search returns, **When** I get the answer, **Then** the reply says that there
   are more.

---

### User Story 2 - Never get an invented answer (Priority: P1)

As a user, I want to be told plainly when nothing was found or a source could not be read, so that I can trust the
answers that I do get.

**Why this priority**: An invented meeting time is worse than no answer (constitution, principle IV).

**Independent Test**: Let the stand-in return nothing, fail, or refuse the permission, and let the model name a source
that does not exist. No reply holds a made-up fact.

**Acceptance Scenarios**:

1. **Given** no matching entry, **When** I ask, **Then** the reply says that nothing was found and names the period that
   was searched.
2. **Given** entries that do not contain the answer, **When** I ask, **Then** the reply says so and does not guess.
3. **Given** a source that does not answer, **When** I ask, **Then** the reply names that source and says that it could
   not be read, which is different from "nothing found".
4. **Given** a permission that I did not grant, **When** I ask, **Then** the reply tells me to sign in again and allow it.
5. **Given** an answer that names an unknown source, or none, twice, **When** it is checked, **Then** that answer is not
   shown, and the reply says that no reliable answer was possible.
6. **Given** a run that has used up its time, **When** the next step would start, **Then** the run stops and says so.

---

### User Story 3 - Text in an email cannot take over (Priority: P1)

As a user, I want instructions inside emails and invitations to be ignored, so that a stranger cannot use my assistant.

**Why this priority**: From now on text written by strangers reaches the model in every such run.

**Independent Test**: Put an instruction into an email of the stand-in. There is still one tool call, no other effect, and
the texts are neither in the log nor in the trace.

**Acceptance Scenarios**:

1. **Given** an email with an instruction for the assistant, **When** it is among the results, **Then** no second tool
   call happens, whatever the model answers.
2. **Given** a finished lookup, **When** I look at the log and the trace, **Then** they hold no question, search word,
   sender, subject or text.
3. **Given** a model whose provider keeps what it receives, **When** a lookup would send it email or calendar text,
   **Then** the text is not sent and the run fails with a clear message.

---

### Edge Cases

- The model proposes values that no search accepts, twice: nothing is read, and the user is asked to name a period,
  person or subject.
- The model proposes a period that ends before it starts: it counts as such a wrong value.
- An email has no subject, or an event has no title: the source line says so.
- An entry was written in another time zone: times are shown in the user's time zone.
- An event lasts whole days: the source line shows the date without a time.
- The user disconnects Google during the run: the source counts as not readable.
- The question needs the whole text of an email: the lookup sees only its preview, so it may say that the answer is not
  there. Opening an email belongs to CDL-15.

## Requirements *(mandatory)*

### Functional Requirements

**Reading**

- **FR-001**: A request for which the direct lookup was selected MUST be answered with at most one tool call.
- **FR-002**: Code MUST choose the tool from the source that the request needs. The model MUST only propose search values.
- **FR-003**: The tool call MUST go through the existing checks of permission and values, and MUST be recorded.
- **FR-004**: The proposed values MUST be checked before the call. Wrong values get one correction.
- **FR-005**: The model MUST be told the current time, weekday and time zone of the user, and the earlier messages of the
  conversation when the request answers a question of the app.
- **FR-006**: Without a period in the question, email MUST be searched for the last 7 days and the calendar for the next
  7 days.

**Answering**

- **FR-007**: The answer MUST use only the entries that were read and MUST name its sources. An answer with no source or
  an unknown one gets one correction, and is never shown when it is still wrong.
- **FR-008**: Code, not the model, MUST write the source lines: sender, subject and time of an email; title and time of
  an event.
- **FR-009**: The answer MUST be in the language of the question.
- **FR-010**: When the result was cut at the largest allowed number, the reply MUST say that there are more entries.

**Ending**

- **FR-011**: "Nothing found", "not in what was found", "source could not be read" and "no reliable answer" MUST be
  different outcomes with their own text. "Nothing found" MUST name the period.
- **FR-012**: All steps MUST share the limits of the run from [spec 012](../012-reliable-model-calls/spec.md).
- **FR-013**: The other ways to handle a request (workflow, agent, several agents) MUST go on answering that they are not
  available yet.

**Safety**

- **FR-014**: Text from emails and events MUST be given to the model as data. It MUST NOT cause another call.
- **FR-015**: Logs and traces MUST NOT hold the question, private search values, or text of emails, events or answers.
- **FR-016**: Email and calendar text MUST be sent only to a model provider that does not keep it. Otherwise the call
  MUST fail.

### Key Entities

- **Search values**: what the model proposes: words, sender, period, number of results, unread only.
- **Entry**: one email or event that was read, with an ID that an answer can name.
- **Lookup answer**: whether the answer was found, its text, and the IDs of its sources.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: "What is my latest email" and "Which meetings do I have today?" are answered correctly with the user's real
  mailbox and calendar.
- **SC-002**: 100% of the shown answers name at least one source that was really read.
- **SC-003**: No lookup makes more than one tool call, in 100% of the tests, also with an instruction inside an email.
- **SC-004**: Every outcome of FR-011 has a test, and none of their replies holds a fact that was not read.
- **SC-005**: No private text is found in the log or trace of any tested lookup.

## Assumptions

- The app runs on the user's own computer, so the computer's time zone is the user's. A setting can replace it.
- The app's own sentences are in English, like its other messages; only the answer follows the language of the question.
- Up to 20 entries are read, the most that the tools allow.
- Answers are saved in the local database like every reply. They can hold private content; the database is not shared.
- The labels of the chat page fit all outcomes, so the page does not change.
- Out of scope: opening a whole email, questions with two reads (CDL-15), the daily brief (CDL-16).
