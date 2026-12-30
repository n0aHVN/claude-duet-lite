# Implementation Plan: Send a Reply or a New Email after Approval

**Branch**: `005-approval-send-reply` (spec name; work is on `dev`) | **Date**: 2026-12-29 | **Spec**: [spec.md](./spec.md) |
**Decisions**: [ADR 0013](../../docs/adr/0013-send-a-reply-after-approval.md), [ADR 0014](../../docs/adr/0014-send-a-new-email-to-a-typed-address.md)

## Summary

A new registered workflow, `email-reply`, finds one email, opens it, lets a model write the text and saves a card. The run then ends as
`WAITING_APPROVAL`. A new package, `approval`, owns the card: it binds the decision to the exact content, lets only one press win, sends once
through the checked tool path and records the result. The model never sees a tool that sends. The page shows the card with an editable text
and the buttons **Approve and send** and **Deny**.

A second workflow, `new-email` (CDL-56), writes to an address that the user typed. It uses the same card, approval and sending. Two rules are its own: code, not
the model, selects the address from the messages of the user, and the model that writes gets nothing from the mailbox.

## Technical Context

**Language/Version**: Java 21; TypeScript for the page

**Primary Dependencies**: only what exists. The Gmail client library can already send; the message is built in our code.

**Storage**: PostgreSQL, one migration (V9): `approval` and `outgoing_email`. The key against a second sending is a row in `run_step`.

**Testing**: JUnit with a fake Google and a fake model, Testcontainers, Node's test runner. 8 made-up requests for a reply and 6 for a new
email with the real model, once. Hand tests that send real email only to the user's own address.

**Performance Goals**: a card within 30 s, a result within 10 s after Approve (SC-004)

**Constraints**: at most one email for each approval; one recipient; text of at most 2,000 characters; approval valid for 15 minutes (setting
`app.approval.valid-for`)

**Scale/Scope**: one user, one waiting card for each conversation

No open questions. How long a card is valid can be changed later without code.

## Constitution Check

Checked before research and again after design: **pass, no exceptions**.

| Principle | How the design meets it |
|---|---|
| I. Simplest pattern | The steps are always the same, so it is a registered workflow, not an agent |
| II. Backend decides | Code selects the path, takes the recipient from the answered email or from the messages of the user, and authorizes the sending. The model writes only the content |
| III. Determinism | Output schema with one correction; fixed limits; sending is never retried |
| IV. Evidence | The card names the answered email, which is saved as a source of the run. A new email states only what the user wrote |
| V. Defence in depth | The sending tool belongs to the approval step only; policy, fingerprint, one-time decision, key in the database and the connector's own check of the recipient are separate controls |
| VI. Evaluation | Tests of every refusal, double press, restart and unclear result; labelled routing cases for replies |
| Non-negotiables | A reply to the sender or a new email to a typed address, each after approval of the exact content; no mailbox content in a new email; no deletion; records without content; explicit end states |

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
backend/src/main/resources/  new: db/migration/V9__approval.sql, prompts/request-analysis/v5 and v6 (v6 knows `new-email`), prompts/reply-writing/v1, prompts/email-writing/v1
frontend/               new: components/EmailCard.tsx, lib/card.ts; changed: Chat.tsx, ConnectionCard.tsx, lib/conversation.ts, lib/api.ts, app/actions.ts
evaluation/             cases/route.json: requests for a reply and a new email
docs/                   architecture, data model, API, security, UI, runbook, test plan, class notes, diagrams, code map in CLAUDE.md
```

**Structure Decision**: `approval` knows nothing about how a text was written, so CDL-29 can give it an event later. `workflows` cannot send:
it only hands a card to `approval`. Only `approval` may use the caller that can reach the sending tool.

## Delivery order

1. Storage, approval rules and their tests. Nothing can be sent yet.
2. Sending once through the tool path, with the unclear and restart cases.
3. The workflow that writes the reply, routing and the permission of Google.
4. The card in the chat, then documents and the hand test of CDL-55.
5. CDL-56: the address, the second workflow and the editable subject, then its hand test.

## Risks

| Risk | Answer |
|---|---|
| Gmail drops our mark on the sent email, so an unclear result cannot be checked | Checked first in the hand test. Fallback: match by thread and time, see research R6 |
| A search finds several emails for "the Alpha email" | The app asks which one and lists them; the choice is a normal follow-up |
| The new routing prompt changes other routes | The labelled cases run once with v4 and v5. v4 stays in the repository |
| Mailbox text reaches a new email through the conversation | Its writer gets only messages that the user typed; a test puts a marked text into emails and answers and searches the prompt for it |
| The user presses Approve without reading | The card shows address, subject and full text; this risk remains and is named in the security document |

## Complexity Tracking

None.
