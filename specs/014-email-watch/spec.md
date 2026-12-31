# Feature Specification: Email Watch

**Feature Branch**: `014-email-watch` (spec name; work is on `dev`)

**Created**: 2026-12-30

**Status**: Clarified and [planned](./plan.md) on 2026-12-30. Not built yet.

**Tickets** (`docs/backlog.md`): CDL-47 (stories 1 to 3), then CDL-49 (story 4)

**Input**: User description: "Urgent email reported in the chat at once, the rest once an hour (CDL-47), and reply to a message that the app started
(CDL-49), with the acceptance criteria in docs/backlog.md. A fixed workflow started by a timer, not an agent; it only reads email and
writes chat messages. Reuse the priorities, the kept emails, the sources and the conversation that exist. Demo project: keep it
small."

**Builds on**: [spec 004](../004-daily-brief-skills/spec.md) (priority of an email with its reason, kept emails, opening a source)
and [spec 003](../003-harness-agent/spec.md) (conversation, follow-up questions, continuing after a stop)

> **App message**: a message that the app writes in the chat without a request. It is an *urgent message*, an *hourly message*
> about the other email, or a *notice* about the watch itself, for example that Gmail cannot be read.
>
> **Signal**: a short word from Gmail that something in the inbox changed. It holds no email.
>
> **Check**: one look for new email. A signal starts it.
>
> **Catch-up**: the first check after the app was off or the computer slept.

## Clarifications

### Session 2026-12-30

- Q: Which emails are reported when the app was off for a while and runs again? → A: Only the urgent ones that
  arrived since then, at most of the last 24 hours, summed up in one message. When the app was off for longer, it says which period
  it did not look at. While the app runs, urgent email is reported at once and the rest once an hour.
- Q: Does the hourly message leave out an email that the daily brief has already shown? → A: No. The two work independently.
- Q: How is the watch turned on and off? → A: It is on by default. The user turns it off with one setting of the app and starts the app
  again. There is no button on the page.
- Q: How does the user reply to an app message? → A: With a Reply button on the message; the page then shows which one is being replied
  to. The user can also just write, without the button.
- Changed by the owner after the plan: urgent email is not looked for every few minutes. Gmail signals new email, and the app looks at once.
  Late or lost signals are accepted; there is no regular check as a fallback.
- Q: What does the hourly message say about email of low priority? → A: It describes it like the other email, also when there is nothing
  else.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Hear about urgent email at once (Priority: P1, CDL-47)

I want the app to write to me in the chat when an urgent email arrives, so that I do not have to ask for it.

**Why this priority**: It is the purpose of the feature. The hourly message and the replies build on it.

**Independent Test**: With made-up emails, let one urgent and one ordinary email arrive, run a check and look at the chat.

**Acceptance Scenarios**:

1. **Given** a new email with the priority high, **When** the next check runs, **Then** the chat shows an urgent message with the
   sender, the subject, why it is urgent, and the email as a source that can be opened.
2. **Given** three new urgent emails, **When** one check finds them, **Then** they share one message.
3. **Given** no new email since the last check, **When** a check runs, **Then** no message appears and no model is called.
4. **Given** a new email that is not urgent, **When** a check runs, **Then** no message appears and the email waits for the hourly
   message.
5. **Given** an email that says "URGENT" but needs nothing today, or that tells the app what to do, **When** it is ranked, **Then**
   its content decides the priority and nothing else happens.
6. **Given** an urgent email that was deleted or moved to the trash after it was found, **When** the message is written, **Then** that
   email is left out.
7. **Given** the app was off for a night and 2 urgent and 9 other emails arrived, **When** it runs again, **Then** one urgent message
   sums up the 2, and the 9 are not reported, then or later.

---

### User Story 2 - One message an hour about the rest (Priority: P2, CDL-47)

I want one short message an hour about my other new email, so that I stay informed without being disturbed all the time.

**Why this priority**: It completes the picture, but the urgent messages are useful without it. It needs User Story 1.

**Independent Test**: Let several ordinary emails arrive, let an hour end, and count the messages and the emails in them.

**Acceptance Scenarios**:

1. **Given** four waiting emails with the priority normal and two with low, **When** the hour ends, **Then** one hourly message
   describes all six with their sources, the four first.
2. **Given** only two waiting emails, both with low, **When** the hour ends, **Then** one hourly message describes them.
3. **Given** no waiting email, **When** the hour ends, **Then** no message appears.
4. **Given** an email that an urgent message has reported, **When** the hour ends, **Then** it is not reported again.
5. **Given** the model cannot write the hourly message, **When** the hour ends, **Then** the message is a list of senders and
   subjects made by code.
6. **Given** an email that could not be ranked in 3 tries, **When** the hour ends, **Then** it is listed as not classified.

---

### User Story 3 - Messages that are reliable and do not disturb (Priority: P2, CDL-47)

I want app messages to arrive exactly once and never get in the way of what I am doing in the chat.

**Why this priority**: Repeated or lost messages would make the watch useless. It needs User Story 1.

**Independent Test**: Stop the app at different moments of a check, start it again, and count how often each email is reported. Type
a text while a message arrives.

**Acceptance Scenarios**:

1. **Given** the app stops during a check, **When** it runs again, **Then** each new urgent email is reported once, and none is lost.
2. **Given** a text that is typed but not sent, **When** an app message arrives, **Then** the text and the cursor stay as they are.
3. **Given** messages that arrived while the page was closed, **When** the page is opened, **Then** they are shown and marked as new.
4. **Given** the user's own message could not be sent, **When** the page shows the problem, **Then** the app messages stay visible.
5. **Given** an app message arrives while the app waits for the user's answer to a question, or while an approval card is open,
   **When** the user answers or presses a button, **Then** it still works as if no message had arrived.
6. **Given** Gmail cannot be read for several checks in a row, **When** the first of them fails, **Then** one notice says so, and no
   further one appears until reading worked again and then fails anew.
7. **Given** the user disconnects Google, **When** it is done, **Then** the checks stop and the list of found emails is deleted.

---

### User Story 4 - Reply to an app message (Priority: P3, CDL-49)

I want to reply to a message that the app started, so that I can ask more about it.

**Why this priority**: The messages are useful without it. It needs the messages of User Story 1.

**Independent Test**: Reply "What exactly did Minh write?" to an urgent message about an email of Minh, and compare the answer with
that email.

**Acceptance Scenarios**:

1. **Given** an urgent message about one email, **When** the user asks "What exactly did Minh write?", **Then** the app reads that email
   again in Gmail and answers with it as the source.
2. **Given** several app messages, **When** the user presses Reply on an older one and writes "What does it say?", **Then** the answer is about
   the email of the picked message and not of the newest one.
3. **Given** an hourly message about four emails, **When** the user asks "What does that email say?", **Then** the app asks which one.
4. **Given** the email is gone from Gmail, **When** the user asks about it, **Then** the app says that it no longer exists.
5. **Given** the user writes "Reply that I will come" to an urgent message, **When** the app handles it, **Then** the usual approval
   card appears and nothing is sent before the approval.
6. **Given** a message of another user, **When** somebody tries to reply to it, **Then** the app refuses and reveals nothing about it.

### Edge Cases

- The app was off for a weekend: only the last 24 hours are read, and the app names the period before that.
- The app was off and nothing urgent arrived: no message, unless it was off for more than 24 hours.
- Email that waited for the hourly message when the app stopped: it is not reported any more. The daily brief still shows it.
- An email of the catch-up that cannot be ranked in 3 tries: a notice lists it as not classified, because it may be urgent.
- The computer slept: the same as if the app had been off.
- The watch was turned off and on again: the same as if the app had been off. Messages that are in the chat already stay.
- Gmail could not be read for a while, but the app ran: the next check that works handles the email as usual, at most 24 hours back.
- Only the page was closed: the checks went on, and the messages are there when it is opened.
- More new emails than one check may read: the oldest are read first, and nothing is skipped.
- An email that the daily brief has already shown is still reported by the watch. It keeps its priority, without another model call.
- Email that the user sent, drafts, spam and trash: never reported.
- The user has never written in the chat: the first app message starts a conversation.
- The user replies without the button and it is not clear which email is meant: the app asks, like for other answers.
- The user pressed "New conversation" and has sent nothing yet: the message still belongs to the latest saved conversation. The page
  says that there is a new message there and does not leave the empty page by itself.
- Signals arrive during a check: one more check follows it, not beside it.
- A signal is late or lost: the email is found with the next signal, or at the next start of the app.
- A signal without new email, for example because an email was marked as read: nothing happens.
- The signals are not set up in Google Cloud: one notice says so, and no email is watched.
- The end of an hour and a check fall together: an email is still reported only once.
- The sign-in with Google has expired: it is reported once, with the way to sign in again.
- The model is unavailable for a check: the emails are tried again a minute later, and it counts as one failed try.

## Requirements *(mandatory)*

### Functional Requirements

**Checks (CDL-47)**

- **FR-001**: While Google is connected and the watch is on, the app MUST look for new email as soon as Gmail signals a change in the inbox, and
  once after each start. The interval of the hourly message MUST be a setting. The watch MUST be on by default, and one setting MUST turn
  it off from the next start of the app.
- **FR-002**: A check without new email MUST call no model and show nothing.
- **FR-003**: A check MUST look for email that arrived since the last check that worked, but at most 24 hours back. When that check was
  longer ago, one notice MUST name the period that was not looked at. The very first check looks for email from then on.
- **FR-004**: A catch-up MUST report only emails with the priority high, all in one urgent message. The others of that time, and those
  that waited for the hourly message when the app stopped, MUST NOT be reported. A catch-up happens after a start of the app, and when the
  app did not listen for signals for more than 15 minutes, because the computer slept.
- **FR-005**: One check MUST read at most 20 new emails, the oldest first. When there are more, the next check MUST follow at once. A
  catch-up MUST read up to 100, the newest first, and say so when there were more.
- **FR-006**: Only received email counts. Email that the user sent, drafts, spam and trash MUST be left out.
- **FR-007**: Each new email MUST be ranked once, by the same rubric and checks as in the daily brief
  ([spec 004](../004-daily-brief-skills/spec.md) FR-025 to FR-027). A priority that is already kept MUST be used again.
- **FR-008**: When ranking fails, the email MUST be tried again after a minute, 3 tries in total. After that it counts as
  not classified.
- **FR-009**: A user's request MUST NOT be able to start a check or an hourly message, and the model MUST NOT be able to choose them.
- **FR-010**: Two checks, or two hourly messages, MUST NOT run at the same time for one user.

**Messages (CDL-47)**

- **FR-011**: Emails with the priority high MUST be reported by the check that ranked them, all in one urgent message.
- **FR-012**: At the end of each hour, one hourly message MUST describe each waiting email in one or two sentences, those with the priority
  normal first and then those with low, and list those that are not classified. It describes at most 20; more are listed with sender and
  subject. One message holds at most 100 emails; the rest goes into the next one. Without waiting email there MUST be no hourly message.
- **FR-013**: When the model cannot write the hourly message, code MUST write a list of senders and subjects.
- **FR-014**: An hour that failed MUST NOT be repeated. Its emails MUST go into the next hourly message.
- **FR-015**: An urgent message MUST give sender, subject and the reason of the priority for each email. Code MUST build it from these
  values, without another model call.
- **FR-016**: Each email in a message MUST be a source that can be opened like the sources of other answers.
- **FR-017**: Before a message is written, the app MUST ask Gmail whether each email still exists. A deleted email, or one in the
  trash, MUST be left out. When none is left, there MUST be no message.
- **FR-018**: Each email MUST be reported at most once, also after a stop or restart at any moment. A stop MUST NOT lose an urgent email
  of the last 24 hours.
- **FR-019**: When Gmail, its signals or the model fails, one notice MUST name what failed. It MUST NOT be repeated while the same failure
  goes on.
- **FR-020**: Text of an email MUST NOT set its own priority, start an action, or cause a read beyond those of the fixed steps. The
  watch MUST have no way to send, create, change or delete anything in Gmail or Calendar. Asking Gmail for signals changes no email. A
  signal MUST only start a check; nothing in it is used.

**In the chat (CDL-47)**

- **FR-021**: An app message MUST belong to the latest conversation of the user, or start one when there is none.
- **FR-022**: An app message MUST look different from an answer: it shows "Urgent", "Hourly update" or "Notice" and
  its time.
- **FR-023**: While the page is open, a new app message MUST appear without reloading, within 10 seconds.
- **FR-024**: Messages that the user has not seen MUST be marked as new, also after the page was closed. They count as seen once the
  page has shown them.
- **FR-025**: An arriving message MUST NOT change typed text, move the cursor, or remove another message. A failed send MUST NOT
  remove an app message.
- **FR-026**: An app message MUST NOT close an open question of the app and MUST NOT change or replace an approval card.

**Data and records (CDL-47)**

- **FR-027**: The app MUST keep a list of the emails that it found. It MUST hold no content of an email. An entry MUST be removed one
  day after it was dealt with.
- **FR-028**: Disconnecting Google MUST stop the watch and delete the whole list. The first check after connecting again is a very first
  check (FR-003).
- **FR-029**: Each check that calls a model, and each app message, MUST be recorded with its result, cost and time, within the limits of
  a daily brief. Records and logs MUST hold no content of an email. A check that found nothing urgent MUST NOT appear in the chat.

**Replies (CDL-49)**

- **FR-030**: The user's next message MUST be able to refer to an app message and to the emails that it named, like to an earlier
  answer ([spec 003](../003-harness-agent/spec.md)).
- **FR-031**: Each app message MUST have a button Reply. The page MUST show above the chat box which message is picked, and the pick MUST be
  possible to undo. It ends when the user's message is sent. Vague words such as "it" MUST then mean the email of the picked message.
- **FR-032**: The text of an app message comes from email. It MUST reach a model only marked as untrusted data.
- **FR-033**: A question about an email MUST read it again in Gmail. When it is gone, the answer MUST say so.
- **FR-034**: Only the owner MUST be able to reply to an app message. For anyone else it MUST look as if it did not exist.
- **FR-035**: Selection of the path, permissions and approvals MUST be the same as for every other request. An app message MUST NOT
  count as a message that the user typed: it MUST NOT supply the recipient of a new email or the details of an own event.

### Key Entities

- **App message**: a message without a request: kind (urgent, hourly or notice), text, time, sources, whether it was seen, and its
  conversation.
- **Watch state**: per user, whether the watch is on, up to when email has been looked at, and the failure that was reported last.
- **Found email**: a reference to an email in Gmail, when it was found, its state (waiting, done, not classified), the number of
  tries, and the message that reported it, if any. No content.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: While the app runs and Google is connected, an urgent email is usually in the chat within 1 minute of its arrival.
- **SC-002**: In a test with 20 made-up emails, 5 of them urgent, with a stop in the middle, each urgent email is reported exactly once
  and no other one more than once.
- **SC-003**: 12 checks in a row without new email call no model.
- **SC-004**: With one stop at each step of a check and of an hourly message, no email is reported twice.
- **SC-005**: An email that holds instructions leads to no action in all test cases, and one that only calls itself urgent is not
  reported as urgent.
- **SC-006**: Typed text is unchanged after 5 arriving messages.
- **SC-007**: At least 7 of 10 replies to app messages are answered from the right email with a real model.

## Assumptions

**Defaults that the owner has not discussed**

1. Emails that the user has already opened in Gmail are reported too.
2. The watch runs day and night, whenever the app runs.

**Other assumptions**

- One person uses the app, with one Google account. The app runs on the user's computer, so nothing is checked while it is off.
- The owner sets up the signals in Google Cloud once, with the steps in the runbook.
- An hour is a full hour of the clock in the user's time zone, for example 11:00 to 12:00.
- 7 of 10 in SC-007 follows the measure for this demo project.
- CDL-47 is built first and is complete without CDL-49.
- Out of scope: notifications outside the chat page, rules for single senders
  (CDL-50), event proposals from the watch (CDL-51), the end-of-day review (CDL-48), a schedule for the daily brief (CDL-27), and a page
  for changing the settings.
