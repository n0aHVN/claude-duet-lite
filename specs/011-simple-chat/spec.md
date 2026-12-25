# Feature Specification: Simple chat page

**Feature Branch**: `011-simple-chat` (spec name; work is on `main`)

**Created**: 2026-12-24

**Status**: Draft

**Input**: User description: "CDL-42, simple chat page. A signed-in user types a request, sends it and reads the reply; a signed-out user is asked to sign in. Each reply shows the selected path and its reason. When the app asks a question, the user's next message is sent as the answer to it. Waiting, failed and 'not available yet' states are clear; an empty or too long request is not sent. Replies are plain text. Out of scope, in CDL-26: approval card, run history, sources, tool calls, cost."

**Tickets**: CDL-42

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Send a request and read the reply (Priority: P1)

As a signed-in user, I want to type a request and read the reply on a page, so that I can use the app without the
browser console.

**Why this priority**: Without it, no later feature can be tried or shown by a normal user.

**Independent Test**: Sign in, open the page, send "Prepare my daily brief", and read the reply, the path and the reason.

**Acceptance Scenarios**:

1. **Given** I am signed in, **When** I send a request, **Then** my message appears at once and the reply appears below it.
2. **Given** a reply, **When** I read it, **Then** I also see which path the app selected and why.
3. **Given** I am signed out, **When** I open the page, **Then** I am asked to sign in and cannot send anything.
4. **Given** several requests on the page, **When** I look at it, **Then** they are in the order in which I sent them.
5. **Given** a reply that contains markup or script text, **When** it is shown, **Then** I see the characters themselves and
   nothing runs.

---

### User Story 2 - Answer a question from the app (Priority: P2)

As a user whose request was unclear, I want my next message to count as the answer to the app's question, so that I do
not have to repeat myself.

**Why this priority**: Asking back is part of how the app handles unclear requests, but it needs User Story 1.

**Independent Test**: Send an unclear request, get a question, answer it, and check that the answer was linked to the
request that led to the question.

**Acceptance Scenarios**:

1. **Given** the app asked a question, **When** I look at the page, **Then** it says that my next message answers that question.
2. **Given** the app asked a question, **When** I send a message, **Then** it is sent as the answer to that question.
3. **Given** the app asked a question, **When** I choose to ask something else, **Then** my next message is a new request.
4. **Given** the last reply was not a question, **When** I send a message, **Then** it is a new request.
5. **Given** my answer could not be delivered, **When** I send it again, **Then** it still counts as the answer.

---

### User Story 3 - Understand what is happening (Priority: P2)

As a user, I want to see whether the app is working, has failed or cannot do this yet, so that I know what to do next.

**Why this priority**: A reply can take many seconds and several kinds of tasks are not built yet. Without clear states
this looks like a fault.

**Independent Test**: Cause each state once and compare what the page shows.

**Acceptance Scenarios**:

1. **Given** a sent request, **When** there is no reply yet, **Then** the page shows that it is working and a second request
   cannot be sent.
2. **Given** a kind of task that is not built yet, **When** the reply arrives, **Then** it is marked "Not available yet" and
   not as a failure.
3. **Given** a request that failed, **When** the reply arrives, **Then** it is marked as failed and gives the cause.
4. **Given** the app cannot be reached, my session has ended, or no reply came in time, **When** I send a request, **Then** the
   page says which of these happened and what to do, and my text is not lost.
5. **Given** an empty request or one over the limit, **When** I try to send it, **Then** it is not sent, and for a long one I
   see by how much it is too long.

### Edge Cases

- The request holds only spaces or line breaks: it counts as empty.
- The request has exactly 2000 characters: it is sent. With 2001 it is not.
- No reply came in time: the request may still have been handled, so the page says so and does not send it again by itself.
- The reply has no path, because the model failed first: the page shows the failure without a path.
- The reply is long or has line breaks: line breaks are kept and nothing runs off the page.
- The app no longer accepts the question being answered: the page says so, and the next message is a new request.
- The page is reloaded or closed: the conversation on the page is gone. The requests are still recorded by the app.
- A reply has a state that the page does not know: its text is shown with the state's own name.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: A signed-in user MUST be able to type a request of one or more lines, send it, and read the reply.
- **FR-002**: A signed-out user MUST be asked to sign in and MUST NOT be offered a way to send a request.
- **FR-003**: Requests and replies MUST be shown in order and be told apart.
- **FR-004**: Each reply MUST show the selected path in plain words and its reason, if the app selected one.
- **FR-005**: After a question from the app, the next message MUST be sent as the answer to it, and the page MUST say so
  before it is sent.
- **FR-006**: The user MUST be able to leave a question unanswered and send a new request.
- **FR-007**: While a request is being handled, the page MUST show this and MUST NOT send another one.
- **FR-008**: The page MUST tell apart: done, question, declined, partly done, limit reached, waiting for approval, failed and not
  available yet.
- **FR-009**: When no reply was received, the page MUST name the cause (app not reachable, signed out, too slow, request not
  accepted), say what to do, and give the text back to the user. It MUST NOT send the request again by itself.
- **FR-010**: A request that is empty or over 2000 characters MUST NOT be sent. The page MUST show how far a request is
  over the limit.
- **FR-011**: All text from the user, the app, a model or an email MUST be shown as plain text.
- **FR-012**: The page MUST show only what the app returned. It MUST NOT invent progress steps or results.
- **FR-013**: The page MUST NOT keep requests or replies in the browser after it is closed or reloaded.
- **FR-014**: The page MUST be usable with the keyboard alone, and a new reply or error MUST be announced to screen readers.
- **FR-015**: The start page MUST lead a signed-in user to the chat page.

### Key Entities

- **Message**: text by the user or the app, in order.
- **Reply**: the app's answer to one request: text, state, and, if selected, path and reason.
- **Open question**: the last reply, if it is a question that has not been answered or left.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A signed-in user gets from the start page to a sent request in at most two actions besides typing.
- **SC-002**: In tests, 100% of messages that follow an open question are linked to it, and 0% of the others are.
- **SC-003**: Each state in FR-008 and each cause in FR-009 has its own label or message, and all of them are tested.
- **SC-004**: In tests, no empty or too long request leaves the page.
- **SC-005**: In tests, a reply with script text runs nothing.
- **SC-006**: In tests, one press on send causes exactly one request.

## Assumptions

- Starting a request, the 2000-character limit, questions and the reply content exist already (CDL-14) and do not change.
- Most kinds of tasks end as "not available yet" until CDL-15 and CDL-16. The page needs no change when they arrive.
- The reply comes in one piece after the request has ended. Live progress is CDL-26.
- The conversation is only on the page. History, sources, approval, tool calls and cost are CDL-26.
- Page texts are in English, like the rest of the app. Replies keep the language that the app returns.
- After signing in, the user lands on the start page, as today, and opens the chat from there.
