# Feature Specification: Google Connectors and Tool Access

**Feature Branch**: `001-connectors-mcp`

**Created**: 2026-12-23

**Status**: In progress (CDL-8 done)

**Tickets**: CDL-8, CDL-9, CDL-10, CDL-11 (`docs/backlog.md`)

**Input**: User description: "Connectors and MCP, tickets CDL-8 to CDL-11 in docs/backlog.md. Read-only Google scopes for now, one local user, tokens encrypted at rest."

## Clarifications

### Session 2026-12-23

- Q: After the app restarts, must the browser sign in again before it can show mail and calendar? → A: No. The browser is remembered, across restarts, until 7 days after its last use, and the user can sign out.
- Q: Should the user be able to disconnect Google from the app? → A: Yes. It deletes the stored credentials, asks Google to cancel the access and signs the user out; a different account can then be connected.
- Q: What can the assistant search email by? → A: Separate optional fields: keywords, sender, date range and unread only. Gmail's own search language is not accepted.
- Q: Which emails may the assistant search? → A: All mail except Spam and Trash, including archived and sent messages.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Connect my Google account (Priority: P1, CDL-8)

As the local user, I sign in with Google and grant read access to my mail and calendar, so the
assistant can work with my data without ever seeing my password.

**Why this priority**: Nothing else works without an authorized account.

**Independent Test**: Sign in from a fresh installation and confirm the application reports the
account as connected, with read-only permissions, after a restart too.

**Acceptance Scenarios**:

1. **Given** no connected account, **When** the user signs in and grants access, **Then** the account
   is shown as connected.
2. **Given** a signed-in browser, **When** the application restarts, **Then** the account stays
   connected and the browser stays signed in.
3. **Given** the sign-in screen, **When** the user declines or grants only some permissions, **Then**
   the application says which access is missing and reads nothing from that source.
4. **Given** a connected account, **When** stored data and logs are inspected, **Then** no readable
   credential appears.
5. **Given** expired or revoked access, **When** a read is requested, **Then** the user is told to
   sign in again and the read is not retried.
6. **Given** a browser unused for more than 7 days, **When** it opens the application, **Then** it
   must sign in again before any mail or calendar data is shown.
7. **Given** a signed-in browser, **When** the user signs out, **Then** that browser session stops
   working at once and the Google connection stays stored.
8. **Given** a connected account, **When** the user disconnects Google, **Then** the stored
   credentials are deleted, Google is asked to cancel the access, every browser session ends and a
   different account can be connected.

---

### User Story 2 - Read recent email as evidence (Priority: P2, CDL-9)

The assistant searches my recent mail and opens a chosen message, receiving short records that can be
cited.

**Why this priority**: Email is the first source for briefs and investigations.

**Independent Test**: Search a test mailbox and open one result; check each record's source ID,
metadata and excerpt against the original.

**Acceptance Scenarios**:

1. **Given** a connected account, **When** mail is searched, **Then** at most the allowed number of
   records is returned, each with a source ID, sender, subject, date and bounded excerpt.
2. **Given** a result, **When** it is opened, **Then** its metadata and a bounded excerpt are
   returned.
3. **Given** a search with no matches, **When** it runs, **Then** an empty result is returned, clearly
   distinct from a failure.
4. **Given** keywords, a sender, a date range or unread only, alone or combined, **When** mail is
   searched, **Then** only messages matching all given fields are returned.
5. **Given** matching messages in the inbox, archive, sent mail, Spam and Trash, **When** mail is
   searched, **Then** those in Spam and Trash are left out.

---

### User Story 3 - Review upcoming meetings (Priority: P3, CDL-10, US-03)

As the user, I see my upcoming meetings with names, times and attendees taken only from my calendar.

**Why this priority**: Second source; needed for the daily brief and meeting investigation.

**Independent Test**: List events from a test calendar that includes an event without attendees or a
title and compare with the calendar.

**Acceptance Scenarios**:

1. **Given** a connected account, **When** upcoming events are listed for a date range, **Then** each
   record has a source ID, title, start, end, time zone and attendees as the calendar provides them.
2. **Given** an event missing a field, **When** it is listed, **Then** the field is marked missing and
   no value is invented.
3. **Given** a range with no events, **When** it is listed, **Then** an empty result is returned,
   clearly distinct from a failure.

---

### User Story 4 - Use the reads through a controlled tool interface (Priority: P4, CDL-11)

The assistant's components discover and call the mail and calendar reads as described tools, so every
access goes through one checked path.

**Why this priority**: Later agents and workflows depend on it, but it adds no data by itself.

**Independent Test**: List the available tools, call each one with valid and invalid arguments, and
save the exchange.

**Acceptance Scenarios**:

1. **Given** the tool interface, **When** tools are listed, **Then** exactly the three read tools
   appear, each with a description and typed arguments.
2. **Given** invalid or out-of-range arguments, **When** a tool is called, **Then** the call is
   rejected with a message saying what to fix, and Google is not contacted.
3. **Given** a request for an unregistered action such as sending mail, **When** it is called,
   **Then** it is refused.
4. **Given** any tool call, **When** it finishes, **Then** a sanitized trace records the tool, outcome
   and duration.

### Edge Cases

- A temporary Google failure or rate limit: retried a limited number of times, then reported as a
  failure naming the source.
- One source unavailable or unauthorized: the other still works.
- A mail search with no fields: the default date range applies.
- A date range whose end is before its start: rejected as invalid.
- A message with no plain text, an attachment only, or a very long body: excerpt is bounded and may be
  marked missing.
- All-day, cancelled and recurring events, and events in another time zone.
- Email or event text that contains instructions: returned as data only and changes nothing.
- A second Google account signs in while one is connected: it is rejected until the first is
  disconnected.
- Google cannot be reached during a disconnect: the stored credentials are deleted anyway.
- A read is running when the user disconnects: its result is discarded.

## Requirements *(mandatory)*

### Functional Requirements

**Account and credentials (CDL-8)**

- **FR-001**: The user MUST be able to connect one Google account through Google's own sign-in.
- **FR-002**: The system MUST request only identity, read-only mail and read-only calendar event
  access.
- **FR-003**: The system MUST store long-lived credentials encrypted and keep the connection across
  restarts.
- **FR-004**: Credentials MUST NOT appear in logs, traces, tool results, model prompts, responses to
  the browser or the repository. "Credentials" means Google access, refresh and ID tokens, the Google
  client secret and the encryption key.
- **FR-024**: Email and calendar content MUST NOT appear in logs, traces or error messages.
- **FR-005**: The system MUST authorize every read on the server for the connected user only. Requests
  from a browser MUST also come from a signed-in session; scheduled runs need no browser session.
- **FR-019**: A browser MUST stay signed in, across application restarts, until 7 days after its last
  use. "Use" is any request the signed-in browser makes to the application, including opening or
  reloading a page.
- **FR-020**: The user MUST be able to sign out, which ends that browser session immediately and keeps
  the Google connection.
- **FR-021**: The user MUST be able to disconnect Google, which deletes the stored credentials, asks
  Google to cancel the access and ends all browser sessions. If Google cannot be reached, the stored
  credentials MUST still be deleted and the user told to cancel the access in their Google account.
  A read still running at that moment MUST have its result discarded, and no new read may start.
- **FR-025**: Run history and audit entries MUST be kept until the user deletes them, including after a
  disconnect or sign-out. They MUST NOT contain credentials.
- **FR-006**: The system MUST be able to persist users, runs and audit entries for this and later
  features.
- **FR-007**: The system MUST reject a second Google account while one is connected, store nothing from
  it and ask Google to cancel the access it just granted.

**Reads (CDL-9, CDL-10)**

- **FR-008**: The system MUST support searching mail, opening one message and listing calendar events
  in a date range.
- **FR-022**: Mail search MUST accept only these optional fields: keywords, sender, date range and
  unread only. Search operators typed inside a field MUST be treated as plain text.
- **FR-023**: Mail reads MUST cover all mail except Spam and Trash. Opening a message that is in Spam
  or Trash MUST be refused.
- **FR-009**: Each result MUST be an evidence record with source ID, source type, provider
  identifier, retrieval time and bounded excerpt or metadata.
- **FR-010**: The system MUST cap the number of results and the excerpt length. A request for more
  results than the maximum MUST be rejected as invalid; longer excerpts MUST be shortened.
- **FR-011**: The system MUST mark missing fields and MUST NOT fill them with guesses.
- **FR-012**: The system MUST NOT be able to send, delete or change mail or calendar entries.
- **FR-013**: The system MUST distinguish empty results, invalid requests, authorization failures and
  temporary failures.
- **FR-014**: Temporary failures MUST be retried at most twice; authorization failures MUST NOT be
  retried.

**Tool interface (CDL-11)**

- **FR-015**: The system MUST expose the three reads as tools with typed arguments and actionable
  errors.
- **FR-016**: Arguments MUST be validated before any request leaves the application.
- **FR-017**: Only registered tools MUST be callable.
- **FR-018**: Each call MUST produce a sanitized trace, and a sample exchange MUST be saved as
  evidence using synthetic data.

### Key Entities

- **User**: the single local person, identified by their Google account.
- **Google connection**: the user's granted permissions and protected credentials.
- **Browser session**: one signed-in browser, with its last use and expiry; holds no Google
  credentials.
- **Run**: one request handled by the assistant, with its status.
- **Audit entry**: a sanitized record of one tool call and its outcome.
- **Evidence record**: one citable item from mail or calendar.
- **Tool definition**: a named read operation with its allowed arguments.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: The user connects their account in under 2 minutes.
- **SC-002**: One live mail read and one live calendar read succeed with the connected test account.
- **SC-003**: Inspection of stored data, logs and traces finds zero readable credentials.
- **SC-004**: 100% of invalid or unregistered tool calls are rejected before reaching Google.
- **SC-005**: No result set or excerpt exceeds its cap, including when more is requested.
- **SC-006**: Every returned record can be traced to one real message or event.
- **SC-007**: Each story's success and failure paths pass automated tests that need no Google
  account.

## Assumptions

- Defaults: 10 results per call (maximum 20), excerpts up to 500 characters, mail from the last 7
  days, events for the next 7 days.
- The user creates the Google Cloud project and test account. In Google's testing mode, sign-in
  expires after 7 days.
- Only the primary calendar is read; attachments are not read.
- The tool interface uses MCP and runs locally, as fixed by the project brief and ADR 0001.
- Out of scope: drafts and `gmail.compose` (CDL-24), routing, agents, evidence storage and citation
  checks (CDL-18), and UI beyond signing in, signing out, disconnecting and showing the
  connection.
- Only programs on this PC can reach the application and its tool interface; it is not exposed to the
  network.
- Accepted risk: anyone using the same Windows account and browser within the 7 days can use the
  application without signing in. Signing out ends this.
- Real mail and calendar content is never committed to the public repository.
