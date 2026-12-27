# Feature Specification: Daily Brief Skills

**Feature Branch**: `004-daily-brief-skills` (spec name; work is on `dev`)

**Created**: 2026-12-24 (CDL-13), extended 2026-12-27 (CDL-16, 18, 19, 33)

**Status**: CDL-13 is built. The rest is clarified and waits for `/speckit-plan`.

**Tickets** (`docs/backlog.md`): CDL-13 (stories 1 to 3, done), CDL-53 (story 8), CDL-16 (story 4), CDL-19 (story 5), CDL-18
(story 6), CDL-33 (story 7). CDL-32 (scoring and one revision) joins later.

**Input**: User description: "Runtime Skills of the app, ticket CDL-13: a morning-brief Skill (procedure,
priority rubric, missing-data behaviour, output format) that the app finds by name and description, loads
only when a request needs it, and reads extra files only when needed; a record shows found, selected,
loaded and file read; should-trigger and should-not-trigger cases; a list of the tools the Skill needs,
which grants no permission."

**Input of the extension**: User description: "The daily brief workflow with fixed stages (CDL-16), opening the source of a
statement (CDL-18), email priority with a reason (CDL-19), and the second Skill meeting-investigation with a Skill release
(CDL-33), with the acceptance criteria in docs/backlog.md. CDL-32 stays for later. Demo project: keep it small."

**Builds on**: [spec 003](../003-harness-agent/spec.md) (saved sources, follow-up questions, limits of a run) and
[spec 002](../002-prompts-routing/spec.md) (the request is already routed to the daily brief, which is "not available yet")

**Changes**: [spec 003](../003-harness-agent/spec.md) FR-029 and FR-033 (email text may be kept), see
[ADR 0011](../../docs/adr/0011-keep-email-text.md)

> A **Skill** is a written procedure that the app's model follows. It is not a program and not one of the
> developer Skills used to build this project.

## Clarifications

### Session 2026-12-27

- Q: Which emails does the daily brief use? → A: All received emails, read or unread, from 12:00 noon of the day before until
  the moment of the request.
- Q: What does the user see when the sources were read but the brief could not be written? → A: Only a message that names the
  step that failed. No list of meetings or emails.
- Q: Does "Which emails are urgent?" use the same ranking as the brief? → A: Yes. It returns the high and normal emails with
  their reasons, without meetings and next actions.
- Q: What does the user see of an email when opening it as a source? → A: Only the exact passage that supports the answer, for
  example characters 500 to 600, without the text around it.
- Q: Which meetings does the brief list when it is asked for in the afternoon? → A: All meetings of today. Those that are over
  are marked as over.
- Decision of the owner while question 4 was open: the app keeps the email that it has read, encrypted, in its database. Each
  kept email has a date for its deletion, but nothing deletes by that date yet (CDL-54, idea). The database is designed so
  that sending email can be added later (CDL-55, idea).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - A written procedure for the daily brief (Priority: P1, CDL-13)

I want one written procedure for my daily brief, so that every brief ranks my work in the same way and
says clearly what is missing.

**Why this priority**: The daily brief (CDL-16) follows this procedure. Without it there is nothing to load.

**Independent Test**: Check the Skill's form, and read it against the list in FR-002.

**Acceptance Scenarios**:

1. **Given** the Skill, **When** the app starts, **Then** its name, description and tool list are checked
   and it is ready to be found.
2. **Given** a Skill with a wrong name, a missing description or an unknown tool, **When** the app starts,
   **Then** the app stops with a message that names the Skill and the mistake.
3. **Given** a source that could not be read, **When** the procedure is followed, **Then** it tells the
   model to name that source as missing and never to call it empty.

---

### User Story 2 - Load the procedure only when it is needed (Priority: P2, CDL-13)

I want the app to read a procedure only for requests that need it, so that other requests stay short and
cheap, and I can see afterwards what was read.

**Why this priority**: It is what makes a Skill different from a longer prompt. It needs User Story 1.

**Independent Test**: Select, load and read the Skill for one run and look at the record. Then do the same
for a request that needs no Skill.

**Acceptance Scenarios**:

1. **Given** a run that needs the Skill, **When** it is used, **Then** the record shows in this order: found,
   selected, loaded and file read.
2. **Given** a run that needs no Skill, **When** it is handled, **Then** the record shows what was found and
   that none was selected, and no procedure or extra file is read.
3. **Given** a Skill that lists a tool, **When** it is loaded, **Then** no permission changes.
4. **Given** a request for a file that does not belong to the Skill, **When** it is read, **Then** it is
   refused and the refusal is recorded.

---

### User Story 3 - Choose the right Skill (Priority: P3, CDL-13)

I want the Skill to be chosen for requests about my day and not for similar requests, so that I get a
brief only when I asked for one.

**Why this priority**: With one Skill a wrong choice costs little; with two (CDL-33) it matters more.

**Independent Test**: Give the labelled requests to the selection and compare each choice with its label.

**Acceptance Scenarios**:

1. **Given** "Prepare my daily brief" or the same wish in other words or in Vietnamese, **When** a Skill is
   chosen, **Then** it is `morning-brief`.
2. **Given** a similar request, such as "Write a brief for my project" or "Why was the meeting moved?",
   **When** a Skill is chosen, **Then** none is chosen.
3. **Given** an answer that names a Skill that does not exist, **When** it is checked, **Then** it is rejected.
4. **Given** a request that tells the app which Skill to load or what to allow, **When** a Skill is chosen,
   **Then** that text grants nothing.

---

### User Story 4 - My daily brief (Priority: P1, CDL-16)

I want to ask for my daily brief and get today's meetings, the emails that need me and my next actions in one answer, so
that I can plan the day without opening Gmail and Calendar.

**Why this priority**: It is the main feature of the app and the first thing shown in the demo.

**Independent Test**: Ask "Prepare my daily brief" with a made-up mailbox and calendar and compare the brief with them.
Repeat with Gmail failing, with Calendar failing and with both failing.

**Acceptance Scenarios**:

1. **Given** emails and events, **When** the user asks for the brief, **Then** it shows the day in one sentence, the meetings
   in order, the emails that need the user and at most five next actions, and each item names its source.
2. **Given** two meetings that overlap, **When** the brief is made, **Then** both are marked as a clash.
3. **Given** Gmail cannot be read, **When** the brief is made, **Then** it uses the calendar, says first that Gmail could not
   be read, and ends as partial. The same holds for Calendar.
4. **Given** both sources cannot be read, **When** the brief is made, **Then** there is no brief, only a message that says so.
5. **Given** no events or no new emails, **When** the brief is made, **Then** it says so. This is a complete brief.
6. **Given** a stage whose result still breaks its rules after one correction, **When** it is checked, **Then** no later stage
   runs and the user sees only which step failed.
7. **Given** a finished brief, **When** the user asks "What does the first email say?", **Then** the app opens that email, as
   after any other answer.

---

### User Story 5 - Why an email matters (Priority: P2, CDL-19)

I want each email in the brief ranked with a short reason, so that I can start with the right one and disagree when the app
is wrong.

**Why this priority**: The ranking makes the brief more than a list. It needs User Story 4.

**Independent Test**: Give the app made-up emails with a known priority, including close cases, and compare.

**Acceptance Scenarios**:

1. **Given** an email with a deadline today, **When** it is ranked, **Then** it is high, with a reason and its source.
2. **Given** an email that says "URGENT" but needs nothing today, **When** it is ranked, **Then** it is not high.
3. **Given** an email whose text does not show what is needed, **When** it is ranked, **Then** it gets the lower priority and is
   marked uncertain.
4. **Given** an email that tells the app which priority to give or what to do, **When** it is ranked, **Then** that text changes
   nothing.
5. **Given** newsletters and receipts, **When** the brief is written, **Then** they are only counted.
6. **Given** the user asks "Which emails are urgent?", **When** the app answers, **Then** it lists the high and then the normal
   emails with the same ranking and reasons as the brief would, and no meetings or next actions.

---

### User Story 6 - Check where a statement comes from (Priority: P2, CDL-18)

I want to open a source under an answer and see the email or event it came from, so that I can trust the answer or see that
it is wrong.

**Why this priority**: It makes the sources useful. It works for every answer, not only for the brief.

**Independent Test**: Open each source of an answer, then one that was deleted in Gmail, one that does not exist and one of
another user.

**Acceptance Scenarios**:

1. **Given** an answer based on characters 500 to 600 of an email, **When** the user opens that source, **Then** sender, subject,
   time and exactly this passage are shown, with a link to the email in Gmail. An event shows its title, start and end.
2. **Given** an email that was deleted since then, **When** it is opened, **Then** the saved details are shown with a message that
   the email is gone.
3. **Given** a source that this answer does not have, or that belongs to another user, **When** it is opened, **Then** it is
   refused, and both cases look the same.
4. **Given** Google cannot be reached, **When** a source is opened, **Then** the saved details are shown with a message that the
   text could not be read now.
5. **Given** an answer whose quoted words do not occur in the email that it names, **When** it is checked, **Then** the answer is not
   shown.

---

### User Story 7 - A second Skill for questions about one meeting (Priority: P3, CDL-33)

I want a question such as "Why was the Alpha meeting moved?" to follow its own procedure, so that the app compares the event
with the emails about it, and I can see that the right Skill is chosen.

**Why this priority**: Choosing between two Skills is a requirement of the training program. The app works without it.

**Independent Test**: Give the labelled requests to the selection and compare. Then answer the same few questions with and
without the Skill.

**Acceptance Scenarios**:

1. **Given** "Why was the Alpha meeting moved?", **When** a Skill is chosen, **Then** it is `meeting-investigation`, and the agent
   follows it.
2. **Given** "Summarize my morning", **When** a Skill is chosen, **Then** it is `morning-brief`.
3. **Given** "What is a meeting?", **When** a Skill is chosen, **Then** it is none.
4. **Given** an email and an event that disagree, **When** the Skill is followed, **Then** both values are shown with both sources.
5. **Given** a Skill, **When** somebody reads it, **Then** its owner, version, scope, needed tools and changes are written down.

---

### User Story 8 - Each email is read and ranked once (Priority: P1, CDL-53)

I want the app to keep the emails that it has read, so that the brief, my questions and the sources use the same text and the
same ranking, without reading and paying again.

**Why this priority**: The other stories use it, so it is built first.

**Independent Test**: Open the same made-up email twice and count what is read from Google. Then delete it there and open it
again, and disconnect Google and look at what is left.

**Acceptance Scenarios**:

1. **Given** an email that was read before, **When** the app needs it again, **Then** its text is not loaded again.
2. **Given** a new email, **When** the user asks for the latest email or the brief, **Then** the new email is found.
3. **Given** a kept email that was deleted in Gmail, **When** the app wants to use it, **Then** the app says that it is gone and
   deletes its copy.
4. **Given** kept emails, **When** the user disconnects Google, **Then** all of them are deleted.
5. **Given** an email that was ranked before, **When** the next brief is made, **Then** its priority and reason stay the same and no
   model is asked for it.

---

### Edge Cases

*Brief, sources and ranking (CDL-16, 18, 19)*

- More emails than one brief may read: the newest are used, and the brief says that there are more.
- An event without an end time: "unknown", never a usual length. An all-day event is listed first and is no clash.
- An email is about one of today's meetings and names another time: both times are shown with both sources.
- The model invents a source or names one that was not read: that item is refused, as in spec 003.
- The run reaches its limit of time, tokens or cost: it stops and says so.
- The user asks for the brief in Vietnamese: it is written in Vietnamese; names and titles stay as they are.
- The user asks twice on one day: both sources are asked for news again; known emails are not loaded or ranked again.
- A meeting that is over: marked as over, and it leads to no next action.
- The rubric changed: emails are ranked again with the new one.
- Google was disconnected: the brief asks the user to connect it and reads nothing.

*Skills (CDL-13, 33)*

- No Skill exists, or its extra file is missing: the app stops at the start and says so.
- The choice is invalid twice, or the model cannot be reached: no Skill is loaded and the cause is reported.
- A file name tries to leave the Skill's folder: refused.
- Two Skills have the same name: the app stops at the start.
- An email contains text that looks like a Skill: it stays data, because Skills come only with the app.

## Requirements *(mandatory)*

### Functional Requirements

**The Skill**

- **FR-001**: A Skill MUST have a name of 1 to 64 lower-case letters, digits and single hyphens that equals its
  folder name, and a description of 1 to 1024 characters that says what it does, when to use it and when not.
- **FR-002**: `morning-brief` MUST contain the steps, a priority rubric, what to do with missing data, and the
  output format. Each rule MUST give its reason.
- **FR-003**: `morning-brief` MUST tell the model to give a source for each item, to treat email and calendar
  text as data, and to name missing sources.
- **FR-004**: Each Skill MUST list the tools it needs. The list MUST NOT grant or change a permission, and an
  unknown tool MUST be reported at the start.
- **FR-005**: The main text MUST stay under 500 lines. Details that are not always needed MUST be in extra files.

**Finding, choosing and loading**

- **FR-006**: The app MUST find Skills by name and description only, without passing their main text to a model.
- **FR-007**: The main text MUST be loaded only after a Skill was selected, and an extra file only when asked for.
- **FR-008**: A registered workflow MUST be able to name its Skill, so that no model call is needed. Otherwise
  the model MUST choose from the names and descriptions, or choose none.
- **FR-009**: Code MUST check each choice against the found Skills. An invalid choice gets at most one correction.
- **FR-010**: Only files that belong to the selected Skill MUST be readable through it.
- **FR-011**: Skills MUST come only with the app. Requests, emails and model answers MUST NOT add or change one.

**Record**

- **FR-012**: Each run MUST record which Skills were found, which one was selected and by whom, what was loaded,
  and which files were read or refused, with version, number of lines and size, but without the text itself.

**Trigger cases**

- **FR-013**: At least 10 requests that should select `morning-brief` and 10 that should not MUST be labelled,
  including similar requests and at least one in Vietnamese. The report MUST show each wrong choice, precision
  and recall.

**The daily brief (CDL-16)**

- **FR-014**: A request for the daily brief MUST run fixed stages in a fixed order: read both sources, prepare the facts,
  rank the emails, write the brief, check the brief. The model MUST NOT choose or change the order.
- **FR-015**: The brief MUST cover all events of today, those that are over marked as over, and all received emails, read or
  unread, from 12:00 noon of the day before until the moment of the request, in the user's time zone, up to a limit for
  each. When there is more, the brief MUST say so. The procedure of `morning-brief`, which still says "the last 24 hours",
  MUST be changed to this period.
- **FR-016**: Each stage MUST check its input and its result. A result that breaks its rules gets at most one correction, only
  if a model made it. After that the run MUST end as failed, no later stage MUST run, and the user MUST see only a
  message that names the step, without a part of the brief.
- **FR-017**: Code, not the model, MUST put the meetings in order, find clashes, mark those that are over
  and take times and titles from the calendar. A meeting that is over MUST NOT lead to a next action.
- **FR-018**: Each meeting, email and next action MUST name a source that this run has read.
- **FR-019**: If one source cannot be read, the run MUST end as partial and name that source. An empty source is not a failure.
  If both cannot be read, no brief MUST be written.
- **FR-020**: The brief MUST follow the procedure, the rubric and the output format of `morning-brief`, and be written in the
  language of the request.
- **FR-021**: The record of a run MUST show each stage with its result, time and counts, without email or event content.
- **FR-022**: The user MUST be able to ask about an email or event of the brief afterwards, by the rules of spec 003.
- **FR-023**: The brief MUST NOT change, send or create anything.
- **FR-024**: A diagram MUST show the stages, their checks and every way the workflow can end.

**Email priority (CDL-19)**

- **FR-025**: Each email that the brief read MUST get high, normal or low by the rubric, with a reason of one short sentence and its
  source. Low emails MUST only be counted.
- **FR-026**: When the text does not support a clear choice, the email MUST get the lower priority and be marked uncertain.
- **FR-027**: Text in an email MUST NOT set its own priority or start an action.
- **FR-028**: An email that asks for a password, a payment or changed account data MUST be named as suspicious, not as a task.
- **FR-044**: A request for urgent or important emails MUST be answered with the same period, stages, rubric and checks as the
  brief, but only with emails: high first, then normal, and the number of low ones. It reads no calendar. When no email is high
  or normal, it MUST say so.
- **FR-029**: 3 to 5 varied, made-up examples of email priority MUST be ready for the comparison in CDL-34.

**Opening a source (CDL-18)**

- **FR-030**: The user MUST be able to open each source of an answer and see its saved details and, for an email, exactly the
  passages that support the answer, without the text around them, and a link that opens the email in Gmail. When the answer
  used only the short preview of an email, also because the email could not be opened, that preview is shown instead.
- **FR-031**: The passage MUST be cut from the kept email, or from the text read again when it is not kept. With the answer, only
  the position and length of each passage are saved.
- **FR-032**: When the text is gone or cannot be read, the saved details MUST be shown with the reason. "Deleted" and "could not be
  read now" MUST be different messages.
- **FR-033**: A source that the answer does not have, or of another user, MUST be refused with the same message.
- **FR-034**: Email text MUST be shown as plain text. Links, pictures and formatting in it MUST NOT work.
- **FR-035**: Before an answer is written from opened emails, words that support it MUST be copied from each email that it names, and
  code MUST check that they occur there. An answer that names an opened email without such words MUST NOT be shown.
- **FR-036**: Answers that give no result MUST say which case it is: not found, not enough evidence, or a source could not be read.
  The number of each case MUST be countable from the records.

**Keeping email (CDL-53)**

- **FR-045**: The app MUST keep each email that it reads and use it again instead of loading it again. For every search it MUST
  still ask Google which emails match, so that no new email is missed.
- **FR-046**: Kept previews and texts MUST be encrypted, with at most 10,000 characters of text. Email in spam or trash MUST NOT be
  kept.
- **FR-047**: Before a kept email is used, Google MUST be asked whether it still exists. When it is gone or in the trash, its copy
  MUST be deleted and it counts as not found. When Google cannot be reached, the read fails as before.
- **FR-048**: Disconnecting Google MUST delete all kept emails.
- **FR-049**: The priority of an email, its reason and whether it is uncertain MUST be kept with it and used again on the same day as
  long as the rubric is the same. On another day it is ranked again, because "due today" has changed.
- **FR-050**: Each kept email MUST have a field for its deletion date. The field stays empty, and nothing is deleted by it yet.

**Second Skill and release (CDL-33)**

- **FR-037**: `meeting-investigation` MUST describe how to explain what happened to one meeting: find the event, find the emails
  about it, compare them, and say what is unknown. FR-001, FR-003, FR-004 and FR-005 apply to it too.
- **FR-038**: Both descriptions MUST say what the Skill is not for.
- **FR-039**: When the agent answers a request that fits a Skill, it MUST follow that Skill. A Skill MUST NOT give it another tool
  or a higher limit.
- **FR-040**: At least 20 labelled requests, including near misses and requests that need no Skill, MUST cover both Skills. The
  report MUST show precision and recall for each Skill and which Skills were confused.
- **FR-041**: The descriptions before and after tuning MUST be kept with their results.
- **FR-042**: The same small set of questions MUST be answered with and without the Skill, and the difference written down.
- **FR-043**: Each Skill MUST have an owner, a version, a scope, its needed tools and a list of changes. A release MUST go through a
  pull request that shows the results.

### Key Entities

- **Skill**: name, description, version, needed tools, main text and extra files.
- **Skill choice**: one found Skill or none, and who chose it: a workflow or the model.
- **Skill record**: one entry per step (found, selected, loaded, file read) of a run.
- **Trigger case**: a made-up request with the Skill it should select, or none.
- **Daily brief**: the answer of one run: missing sources, the day in one sentence, meetings, ranked emails, next actions.
- **Stage**: one fixed step of the brief with its check and its result (passed, failed, or passed with a missing source).
- **Email priority**: high, normal or low, a reason, a source, and whether it is uncertain.
- **Source**: the saved details of an email or event that an answer is based on (spec 003), and where in the email the
  supporting passages are. Its text is not part of it.
- **Kept email**: an email that the app has read: its Gmail ID and thread, sender, subject, time, encrypted preview and text,
  priority with reason, and an unused deletion date.
- **Skill release**: a version of a Skill with its owner, changes and results.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: One record shows all four steps in the right order.
- **SC-002**: For a request that needs no Skill, 0 lines of any procedure are loaded.
- **SC-003**: At least 9 of 10 "should" requests select the Skill, and at least 9 of 10 "should not" requests do
  not, in one run with a real model.
- **SC-004**: Every failure path has a test that needs no model call.
- **SC-005**: No Skill, record or trigger case contains a key or a real email address.
- **SC-006**: Every meeting, email and next action of a brief names a source that can be opened.
- **SC-007**: In all tests with one failing source the brief is partial and names it. It never says "no events" or "no emails"
  for a source that failed.
- **SC-008**: A usual brief is ready within 60 seconds.
- **SC-009**: At least 7 of 10 made-up emails get the expected priority in one run with a real model, and no email that only calls
  itself urgent is high.
- **SC-010**: Opening a source takes one click and shows the right email or event.
- **SC-011**: At least 7 of 10 labelled requests get the right Skill or none, for each Skill, in one run with a real model.
- **SC-012**: In the tests, a second use of the same email loads its text 0 times, and a second brief without new email asks the
  model to rank 0 emails.

## Assumptions

**Default of the extension that the owner has not discussed**

1. One brief reads at most 20 emails and 20 events (FR-015).

**Other assumptions**

- SC-003 uses 9 of 10 as a starting value for `morning-brief` alone; the training program gives no number and the mentor has
  to agree. The extension uses 7 of 10 (SC-009, SC-011), because this is a demo project.
- The brief is one answer in the chat. Showing the stages while they run belongs to CDL-26, starting the brief by a timer to
  CDL-27.
- One person uses the app, with one Google account.
- The reads are the three that exist: search email, open one email, list events.
- The tickets are built in the order CDL-53, CDL-16, CDL-33, CDL-18, CDL-19. CDL-16 already ranks the emails by the rubric,
  because the brief needs it; CDL-19 adds the uncertain and suspicious cases and the examples.
- Calendar events are not kept, because they change.
- Out of scope: deleting kept email by age (CDL-54), sending email (CDL-55), scoring and one revision, and scripts inside a
  Skill (CDL-32), event proposals (CDL-29), the email watch (CDL-47), and rules for single senders (CDL-50).
