# Implementation Plan: Send an Email or Change the Calendar after Approval

**Branch**: `005-approval-send-reply` (spec name; work is on `dev`) | **Date**: 2026-12-29, stories 6, 7 and 8 added 2026-12-30 | **Spec**: [spec.md](./spec.md) |
**Decisions**: [ADR 0013](../../docs/adr/0013-send-a-reply-after-approval.md), [ADR 0014](../../docs/adr/0014-send-a-new-email-to-a-typed-address.md),
[ADR 0006](../../docs/adr/0006-calendar-event-creation.md), [ADR 0015](../../docs/adr/0015-move-a-calendar-event-after-approval.md)

## Summary

A new registered workflow, `email-reply`, finds one email, opens it, lets a model write the text and saves a card. The run then ends as
`WAITING_APPROVAL`. A new package, `approval`, owns the card: it binds the decision to the exact content, lets only one press win, sends once
through the checked tool path and records the result. The model never sees a tool that sends. The page shows the card with an editable text
and the buttons **Approve and send** and **Deny**.

A second workflow, `new-email` (CDL-56), writes to an address that the user typed. It uses the same card, approval and sending. Two rules are its own: code, not
the model, selects the address from the messages of the user, and the model that writes gets nothing from the mailbox.

CDL-29 adds calendar events. One shared step reads meetings from emails: the brief calls it for the emails that it opened, and a third small workflow,
`email-event`, for one email. The model only reads values. Code checks them, looks for the same meeting and for overlaps, and saves one card with up to 5
events. The approval binds the ticked events; each is created once and has its own result. CDL-57 adds a second kind of line to the same card, the move of an
existing event, which code finds.

CDL-58 lets the user describe an event in the chat. A fourth small workflow, `own-event`, reads it from messages that the user typed and hands it to the same checks, card and
creation. A correction in the chat makes a new card that replaces the old one. It is built before CDL-57.

## Technical Context

**Language/Version**: Java 21; TypeScript for the page

**Primary Dependencies**: only what exists. The Gmail client library can already send; the message is built in our code.

**Storage**: PostgreSQL. V9: `approval` and `outgoing_email`. V10 (CDL-29): `calendar_change`, one row for each event of a card. V11 (CDL-58): an event without a
source email, and which card a card replaces. V12 (CDL-57): the existing event of a move. The key against a second sending or creation is a row in `run_step`.

**Testing**: JUnit with a fake Google and a fake model, Testcontainers, Node's test runner. 8 made-up requests for a reply and 6 for a new
email with the real model, once. 15 made-up emails for events, 5 of them without a meeting, once. 12 made-up messages that describe or correct an event, once. Hand tests only with the user's own address and calendar.

**Performance Goals**: a card within 30 s, with a brief within 60 s, a result within 10 s after Approve (SC-004)

**Constraints**: at most one email for each approval; one recipient; text of at most 2,000 characters; approval valid for 15 minutes (setting
`app.approval.valid-for`). Events: at most 5 on a card, no guests, no messages to anybody, no deletion

**Scale/Scope**: one user, one waiting email card for each conversation; cards for events do not replace it

No open questions. How long a card is valid can be changed later without code.

## Constitution Check

Checked before research and again after design: **pass, no exceptions**.

| Principle | How the design meets it |
|---|---|
| I. Simplest pattern | The steps are always the same, so it is a registered workflow, not an agent |
| II. Backend decides | Code selects the path, takes the recipient from the answered email or from the messages of the user, and authorizes the sending. The model writes only the content. For an event it only reads values; code checks them and finds the same meeting and the event to move |
| III. Determinism | Output schema with one correction; fixed limits; sending is never retried |
| IV. Evidence | The card names the answered email, which is saved as a source of the run. A new email states only what the user wrote. The words for title, date, time and location of an event must stand in its email, or for `own-event` in what the user typed, which the card says |
| V. Defence in depth | The sending tool belongs to the approval step only; policy, fingerprint, one-time decision, key in the database and the connector's own check of the recipient are separate controls |
| VI. Evaluation | Tests of every refusal, double press, restart and unclear result; labelled routing cases for replies, new emails and events |
| Non-negotiables | A reply to the sender or a new email to a typed address, each after approval of the exact content; no mailbox content in a new email; calendar writes are only a creation and the move of an own event without guests; no deletion; records without content; explicit end states |

## Source Code

```text
backend/src/main/java/com/claudeduet/
├── approval/           new: ApprovalService, EmailSender, Fingerprint, Card
├── workflows/          new: ReplyWorkflow, ReplyWriter; for CDL-56 NewEmailWorkflow, NewEmailWriter, TypedAddresses
├── harness/            new: SearchValues (taken out of DirectLookup, which uses it too); changed: Outcome
├── mcp/                changed: ToolPolicy (caller APPROVAL), ToolDefinitions (three tools), ToolExecutor (approved call), McpServerConfig
├── connectors/         changed: GoogleCalls (send once), gmail/GmailConnector; new: gmail/OutgoingMessage
├── routing/            changed: RequestAnalysis (intent), RequestAnalyzer (prompt v5, for CDL-56 v6), WorkflowRegistry, PolicyEngine, RunService
├── persistence/        new: Approval, OutgoingEmail and their repositories; changed: Run (decision after its end)
├── security/           changed: GoogleConnectionService (permission to send, deletion on disconnect)
├── llm/                changed: OpenRouterClient (model of the new prompt)
└── api/                new: ApprovalController, CardResponse; changed: RunController, ConversationController, ConnectionController

For CDL-29:
├── approval/           new: EventMaker (creates the ticked events), EventsDraft, EventRules (FR-033), SameMeeting; changed: ApprovalService, Card, Fingerprint
├── workflows/          new: MeetingReader (model), MeetingProposals (checks and card), EventWorkflow; changed: BriefWorkflow, BriefText, ReplyWorkflow (finding one email moves to a class of its own, EmailTarget)
├── mcp/                changed: ToolPolicy, ToolDefinitions (two tools), ToolExecutor, McpServerConfig
├── connectors/         changed: calendar/CalendarConnector (create, find by ID)
├── routing/            changed: RequestAnalysis, RequestAnalyzer (prompt v7), WorkflowRegistry, PolicyEngine, RunService
├── persistence/        new: CalendarChange and its repository; changed: Approval
├── security/, llm/     changed: GoogleConnectionService, OpenRouterClient
├── orchestrator/       changed: FindingPairs (shares its list of common title words with SameMeeting)
└── api/                changed: ApprovalController (events, check), CardResponse, ConnectionController

For CDL-58:
├── workflows/          new: OwnEventWorkflow, OwnEventReader (model); changed: MeetingReader (shares its checks of words), MeetingProposals, EventWorkflow
├── approval/           changed: ApprovalService, EventsDraft (the card that it replaces), Fingerprint
├── routing/            changed: RequestAnalysis, RequestAnalyzer (prompt v8), WorkflowRegistry, PolicyEngine, RunService
└── persistence/, api/, llm/   changed: CalendarChange, Approval, CardResponse, OpenRouterClient

For CDL-57: approval/ EventToMove (finds it) and EventMaker, one more tool, CalendarConnector (move), CalendarChange
backend/src/main/resources/  new: db/migration/V9__approval.sql, prompts/request-analysis/v5 and v6 (v6 knows `new-email`), prompts/reply-writing/v1, prompts/email-writing/v1; for CDL-29 V10__calendar_change.sql, request-analysis/v7, meeting-reading/v1; for CDL-58 V11__own_event.sql, request-analysis/v8, own-event-reading/v1; for CDL-57 V12
frontend/               new: components/EmailCard.tsx, lib/card.ts; changed: Chat.tsx, ConnectionCard.tsx, lib/conversation.ts, lib/api.ts, app/actions.ts; for CDL-29 new: components/EventsCard.tsx, lib/events.ts; for CDL-58 changed: lib/api.ts, lib/card.ts, lib/conversation.ts, lib/events.ts
evaluation/             cases/route.json: requests for a reply, a new email and an event
docs/                   architecture, data model, API, security, UI, runbook, test plan, class notes, diagrams, code map in CLAUDE.md
```

**Structure Decision**: `approval` knows nothing about how a text was written, so CDL-29 gives it events in the same way. `workflows` cannot send:
it only hands a card to `approval`. Only `approval` may use the caller that can reach the sending tool.

## Delivery order

1. Storage, approval rules and their tests. Nothing can be sent yet.
2. Sending once through the tool path, with the unclear and restart cases.
3. The workflow that writes the reply, routing and the permission of Google.
4. The card in the chat, then documents and the hand test of CDL-55.
5. CDL-56: the address, the second workflow and the editable subject, then its hand test.
6. CDL-29: storage and rules for events, then creating once with the unclear and restart cases. Nothing proposes an event yet.
7. CDL-29: reading meetings, the direct request and routing, the step of the brief, the card, then its hand test.
8. CDL-58: storage, the reader, the workflow with its email search and corrections, routing, then its hand test.
9. CDL-57: finding the event, moving it once, the second kind of line on the card, then its hand test. It can be dropped without a change to CDL-29 or CDL-58.

## Risks

| Risk | Answer |
|---|---|
| Gmail drops our mark on the sent email, so an unclear result cannot be checked | Checked first in the hand test. Fallback: match by thread and time, see research R6 |
| A search finds several emails for "the Alpha email" | The app asks which one and lists them; the choice is a normal follow-up |
| The new routing prompt changes other routes | The labelled cases run once with v4 and v5. v4 stays in the repository |
| Mailbox text reaches a new email through the conversation | Its writer gets only messages that the user typed; a test puts a marked text into emails and answers and searches the prompt for it |
| A small model counts "next Friday" wrong | It gets a table of days; code compares the weekday; the card shows date and weekday and can be edited |
| The brief takes longer | One more model call, only when Google allows events. The brief is complete without it (FR-040) |
| Only some events of a card are created | Each has its own result, and nothing is tried again |
| The small model mixes up "from an email" and "from my message" | Both ways end at the same card, which names its source; `own-event` looks for an email itself when day and time are missing |
| A correction in the chat changes the wrong event | Code merges only the named values into one event; when it is not clear which one, the app asks; the new card needs its own approval |
| A fake email moves a real meeting | Only own events without guests, exactly one match, old and new time on the card, approval. The risk of a hasty press remains |
| The user presses Approve without reading | The card shows address, subject and full text; this risk remains and is named in the security document |

## Complexity Tracking

None.
