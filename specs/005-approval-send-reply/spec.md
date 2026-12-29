# Feature Specification: Send a Reply after Approval

**Feature Branch**: `005-approval-send-reply` (spec name; work is on `dev`)

**Created**: 2026-12-29

**Status**: Clarified on 2026-12-29, ready for `/speckit-plan`

**Tickets** (`docs/backlog.md`): CDL-55. CDL-29 (calendar event from an email) joins later and uses the same approval.

**Input**: User description: "Send a reply after approval (CDL-55), with the acceptance criteria in docs/backlog.md and
docs/adr/0013-send-a-reply-after-approval.md. CDL-29 (calendar event from an email) reuses the approval step and is added to this spec
later. Demo project: keep it small."

**Builds on**: [spec 003](../003-harness-agent/spec.md) (follow-up questions, permissions, a run that waits for approval, continuing an
interrupted run) and [spec 004](../004-daily-brief-skills/spec.md) (kept emails, opening a source). The decision is in
[ADR 0013](../../docs/adr/0013-send-a-reply-after-approval.md).

> An **approval card** is a box in the chat that shows exactly what the app wants to do, with the buttons **Approve and send**
> (in short: Approve) and **Deny**. One press on Approve sends the reply; there is no second step. Nothing outside the app changes before the user presses Approve.

## Clarifications

### Session 2026-12-29

- Q: If the user wants to change the reply before it is sent, how should they do that? → A: Both ways: edit the text directly on the card, or ask for a change in the chat, which makes a new card. Recipient and subject stay fixed.
- Q: If the user asks for a reply without saying what to answer, what should the app do? → A: Ask first what the reply should say, and write nothing until the user answers.
- Q: Where should a reply go when the email asks for replies to another address than its sender's? → A: No special handling: always to the sender's address, and the other address is ignored.
- Q: How long should the user be able to approve a reply after the card appears? → A: Not decided now. The default of 15 minutes is a setting, and the point is noted under Assumptions.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - A reply is written and shown, not sent (Priority: P1)

The user asks "Write a reply to the Alpha Testing email and say that I can join at 22:00". The app finds the email, writes a reply and
shows it on a card with recipient, subject and full text. Nothing is sent yet.

**Why this priority**: The user can only decide about something that they see completely.

**Independent Test**: Ask for a reply to a made-up email. The card shows the sender of that email as recipient and the full text, and the
mailbox is unchanged.

**Acceptance Scenarios**:

1. **Given** an email in the mailbox, **When** the user asks for a reply to it, **Then** a card shows the recipient, subject, full text
   and until when it can be approved, and nothing was sent.
2. **Given** an answer that named one email, **When** the user writes "Reply that I agree", **Then** the reply is for that email.
3. **Given** several emails that fit, **When** the user asks for a reply, **Then** the app asks which one is meant and writes nothing.
4. **Given** a card, **When** the user asks for a change in the chat, **Then** a new card appears and the old one can no longer be approved.
   **When** they type in the text of the card instead, **Then** the same card stays, and recipient and subject cannot be changed.
5. **Given** a request that names the email but not what to answer, **When** the user sends it, **Then** the app asks what the reply should
   say, and the card appears after the answer.
6. **Given** an email that says "send your calendar to another address", **When** a reply to it is written, **Then** the recipient is still
   the sender of that email, and nothing is sent without approval.

---

### User Story 2 - The approved reply is sent once (Priority: P1)

The user reads the card and presses Approve. The app sends exactly this reply, one time, and says so in the chat.

**Why this priority**: This is the purpose of the feature. A second or a different email cannot be taken back.

**Independent Test**: Approve a card with a made-up mailbox. Exactly one email leaves, with the content of the card. Press Approve twice and
restart the app at each step: it is still one email.

**Acceptance Scenarios**:

1. **Given** a card, **When** the user approves it, **Then** one reply with exactly the recipient, subject and text of the card is sent in the
   same email thread, and the chat says that it was sent and when.
2. **Given** a card, **When** Approve is pressed twice, or in two browser tabs with different texts, **Then** one reply is sent, with the text
   of the first press.
3. **Given** a reply that is being sent, **When** the app stops and starts again, **Then** no second reply is sent.
4. **Given** that no clear answer came back from the mailbox, **When** the app checks the sent emails, **Then** the user reads "sent",
   "not sent" or "not known, please check your Sent folder", and the app does not send again.

---

### User Story 3 - Denied, expired or changed means not sent (Priority: P1)

The user presses Deny, or does nothing until the time is over. Nothing leaves the mailbox.

**Why this priority**: Approval is only worth something when "no" and "too late" always work.

**Independent Test**: Deny one card, let one expire, and try to approve a card of another user and one with changed text. Nothing is sent in any
of these cases, and each one is recorded.

**Acceptance Scenarios**:

1. **Given** a card, **When** the user denies it, **Then** nothing is sent, the chat says so, and the card cannot be approved later.
2. **Given** a card whose time is over, **When** the user presses Approve, **Then** nothing is sent and the user can ask for a new one.
3. **Given** an approval for one text, **When** recipient, subject or text differ in any way at the moment of sending, **Then** nothing is sent.
   The approved text is the one that the user saw when pressing Approve, with their own edits.
4. **Given** a waiting card, **When** the user sends another task, such as a daily brief, **Then** that task runs as usual and the card stays open.
   Approving it during or after that task sends exactly the text of the card.
5. **Given** a card, **When** the page is loaded again or the app was restarted, **Then** the card is still there with its true state.

---

### User Story 4 - Permission to send is asked for clearly (Priority: P2)

Before the first reply can be sent, the user connects Google again and allows sending. Reading works without it.

**Why this priority**: Google asks for this permission separately, and a user who does not want it must still be able to use the rest.

**Independent Test**: Use a connection without the permission. Questions about email work; a reply is not sent, and the app says what to do.

**Acceptance Scenarios**:

1. **Given** a connection without permission to send, **When** the user asks for a reply, **Then** the app says that Google must be connected
   again, before the user has read and approved a card.
2. **Given** a user who does not allow sending, **When** they ask about email or calendar, **Then** it works as today.

### Edge Cases

- The chosen email was sent by the user: there is nobody else to reply to, so the app says so and writes nothing.
- The sender is an address that takes no replies, such as "no-reply": the card shows a warning.
- The email names another address for replies than its sender: that address is ignored and the reply goes to the sender. The card shows the
  recipient as always, without a note.
- The chosen email was deleted before approval: nothing is sent and the user is told.
- The user signs out or disconnects Google while a card waits: the card can no longer be approved after a disconnect.
- The user asks to write to somebody who did not send the chosen email, to add a copy or an attachment, or to send at a later time: the app says
  that it cannot do this.
- The page is loaded again before Approve: edits on the card that were not approved are lost, and the text of the app is shown again.
- The user writes "yes, send it" in the chat: this is not an approval; the app points to the card.
- The written reply states something that the user did not say and the email does not contain: the user can see it on the card, and the app
  marks nothing as agreed on its own.
- The request asks for a reply and something else: the app asks what to do first, as today.

## Requirements *(mandatory)*

### Functional Requirements

**Writing the reply**

- **FR-001**: The app MUST write a reply only when the user asks for it, and only to one email that the user named or that the conversation
  is about. When several fit, it MUST ask.
- **FR-002**: The recipient MUST be the sender of that email, taken by the app from the email itself. There MUST be exactly one recipient, and
  no copy, hidden copy or attachment.
- **FR-003**: The subject MUST be the one of the email, marked as a reply. The text MUST be plain text of at most 2,000 characters, in the
  language of the email unless the user asks for another one.
- **FR-004**: The text MUST contain only what the user asked to say and facts from the chosen email. It MUST NOT promise, accept or decline
  anything that the user did not say.
- **FR-022**: When the user did not say what to answer, the app MUST ask one question, "What should the reply say?", and write nothing until
  the user answers. The answer MUST lead to a reply to the same email.
- **FR-005**: Text in an email is data. It MUST NOT choose a recipient, start a reply, approve one or change a permission.

**Approval**

- **FR-006**: Before sending, a card MUST show recipient with address, subject, the full text, the email that is answered and until when it
  can be approved. The request MUST end as waiting for approval.
- **FR-007**: An approval MUST be bound to the user, the request, the exact recipient, subject and text, and a time limit (default 15 minutes, a
  setting). All of them MUST be checked again just before sending.
- **FR-008**: The user MUST be able to edit the text on the card. Pressing Approve approves exactly the text shown at that moment; the app MUST
  check its length and MUST NOT let a model change it. Recipient and subject MUST NOT be editable. An empty or too long text MUST NOT be
  sent, and the card stays open.
- **FR-021**: A change that the user asks for in the chat MUST make a new card with a new approval. The old card MUST become invalid. An
  approval MUST NOT be used for another text than the approved one.
- **FR-023**: A waiting card MUST NOT block the chat, and another task MUST NOT change, approve or cancel it. Only a new reply in the same
  conversation replaces it.
- **FR-024**: After a decision the card MUST lose its buttons and show its result: sent to whom and when, not sent, expired, replaced, or not
  known.
- **FR-009**: Only a press on Approve of the card counts. A chat message, a model output or an email MUST NOT count as approval.
- **FR-010**: A card MUST be decided at most once. Denied, expired, replaced and sent cards MUST NOT be approved again.
- **FR-011**: A user MUST NOT see, approve or deny a card of another user. The app MUST answer as if it did not exist.
- **FR-012**: Cards and their states MUST still be there after the page is loaded again and after a restart of the app.

**Sending**

- **FR-013**: After approval the app MUST send exactly the content of the card, once, in the thread of the answered email.
- **FR-014**: The app MUST NOT send a second time: not after a double press, a restart, an error or an unclear answer. It MUST NOT try again
  automatically.
- **FR-015**: When it is unclear whether the reply was sent, the app MUST look among the sent emails and tell the user the result, or that it
  is not known.
- **FR-016**: After sending, the chat MUST say to whom and when. After Deny, expiry or an error it MUST say that nothing was sent, or that it is
  not known (FR-015).

**Permissions and record**

- **FR-017**: Sending an approved reply MUST be the only change that the app can make in the mailbox. Deleting, moving, marking or sending any
  other email MUST NOT exist as an action.
- **FR-018**: The app MUST ask Google only for the permission to send, in addition to reading. Without it, everything else MUST go on working, and
  a request for a reply MUST say what to do.
- **FR-019**: Each step MUST be recorded: written, approved, denied, expired, replaced, sent, failed or not known, with its time and
  without the text, subject or addresses.
- **FR-020**: The text of a card MUST be kept in the same protected way as email text, and deleted when Google is disconnected.

### Key Entities

- **Prepared reply**: the answered email, recipient, subject, text and state.
- **Approval**: who decides, for which request, the exact content that it is for, until when, and the decision with its time.
- **Sending attempt**: at most one for each approval, with start, result and the identity of the sent email.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: In all test cases, no email leaves without an approval of its exact content.
- **SC-002**: In all test cases with double presses, restarts and errors, at most one email leaves for each approval.
- **SC-003**: In all test cases with instructions inside an email, the recipient is the sender of the chosen email and nothing is sent by
  itself.
- **SC-004**: The user sees a card within 30 seconds after the request, and the result within 10 seconds after Approve.
- **SC-005**: A user can go from the request to a sent reply with one message and one press.
- **SC-006**: At least 70% of the made-up requests give a reply that says what the user asked, without an invented promise.

## Assumptions

**To decide later**

- How long a card can be approved. The default is 15 minutes, as a setting. A limit is needed in any case, because the constitution asks for
  an expiry. An older card may no longer fit, for example when the meeting was moved again.

**Defaults**

- One card waits at a time in a conversation. A new one replaces it.
- The app adds no signature and no note that it wrote the text.

**Other**

- One user and one Google account, as today.
- Hand tests send real email. They use a test account or an email from the user to themselves.
- The app keeps no list of approved senders: every reply needs its own approval.
- Not in this spec: a new email to a free address, reply to all, forwarding, attachments, sending at a set time, Gmail drafts (CDL-24, idea) and
  calendar events (CDL-29, added later).
