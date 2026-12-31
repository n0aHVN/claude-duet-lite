# Implementation Plan: Email Watch

**Branch**: `014-email-watch` (spec name; work is on `dev`) | **Date**: 2026-12-30 | **Spec**: [spec.md](./spec.md) |
**Research**: [research.md](./research.md)

## Summary

Gmail signals a change in the inbox through Google Cloud Pub/Sub ([ADR 0016](../../docs/adr/0016-gmail-signals-through-pubsub.md)). A listener
inside the backend waits for the signal and starts a check at once. Code searches Gmail, writes the references of new emails to a list, lets the
existing ranking of the daily brief give each one a priority, and reports the urgent ones in one chat message that code builds. At the end
of each hour a second fixed step asks a model for one or two sentences about each waiting email. An app message is a normal `run` without a
request, so sources, cost, trace and the conversation work as they do today. The chat page asks every 5 seconds for messages that it has
not shown. With CDL-49 the user's next message can refer to such a message, and a Reply button picks one.

## Technical Context

**Language/Version**: Java 21; TypeScript for the page

**Primary Dependencies**: only what exists. Pub/Sub is called over HTTP; the Google auth library for the key of the service account is already
there through the Gmail client. No new dependency.

**Storage**: PostgreSQL, migration `V13__email_watch.sql`: two tables, and two columns in `run`. CDL-49 needs no migration.

**Testing**: JUnit with a fake Google, a fake model and a given time; Testcontainers; Node's test runner. One small run with the real model and
made-up emails; one hand test in the chat for each ticket.

**Performance Goals**: an urgent email is usually in the chat within 1 minute (SC-001): signal a few seconds, one ranking, 5 seconds of the page

**Constraints**: each run has the limits of every other run: 50,000 tokens, 0.02 USD, 140 s. Only one check or hourly message runs at a time.

**Scale/Scope**: one user; 20 emails for each check, up to 100 in a catch-up, 20 described in an hourly message

No open questions: the owner answered them in the clarification session.

## Constitution Check

Checked against version 5.1.0 before research and again after design: **pass, no exceptions**. Version 5.1.0 allows the one subscription.

| Principle | How the design meets it |
|---|---|
| I. Simplest pattern | Two fixed workflows with fixed steps, no agent. They are registered as workflows that only the signal or the timer starts |
| II. Backend decides | Code decides when to look, what is reported and where. The model gives a priority and sentences. The run records workflow and reason |
| III. Determinism | Schema and one correction for each answer; 3 tries for each email; limits of a run; a period has one key and runs once |
| IV. Evidence | Each email in a message is a source; Gmail is asked again before a message is written; a failure is named in a notice |
| V. Defence in depth | Own caller in the tool policy with two reading tools; text of emails is marked as data; the priority follows the rubric and its quote is checked |
| VI. Evaluation | Tests of every failure and of a stop at each step; made-up emails with the real model, also ones that only claim to be urgent |
| Non-negotiables | Reads only; a signal only starts a check; records and the list hold no content; every run ends in an explicit state; an app message never counts as typed by the user |

## Source Code

```text
backend/src/main/java/com/claudeduet/
├── watch/              new: SignalListener, UpdateTimer, EmailWatch, HourlyUpdate, UpdateWriter, WatchText, AppMessages
├── workflows/          new: EmailPriorities (opening, ranking and keeping, taken out of BriefWorkflow); changed: BriefWorkflow,
│                       NewEmailWorkflow and TypedAddresses (only messages that the user typed)
├── persistence/        new: EmailWatchState, FoundEmail and their repositories; changed: Run, RunRepository
├── connectors/gmail/   new: GmailSignals (registers with Gmail, waits at Pub/Sub)
├── mcp/                changed: ToolPolicy (caller WATCH)
├── routing/            changed: WorkflowRegistry (workflows of the timer, not offered to requests)
├── conversation/       changed: ConversationService, ResumeService; for CDL-49 also ConversationContext
├── security/           changed: GoogleConnectionService (disconnecting deletes list and state)
└── api/                new: MessageController; changed: MessageResponse; for CDL-49 RunController
backend/src/main/resources/
├── db/migration/V13__email_watch.sql
├── prompts/hourly-update/v1/
└── application.properties       app.watch.*
frontend/               lib/conversation.ts, lib/api.ts, app/actions.ts, components/Chat.tsx
docs/                   architecture, data model, API, UI, security, runbook, test plan, class notes, diagrams; code map in CLAUDE.md
```

`EMAIL_WATCH` and the three variables for Pub/Sub are also added to the example settings file in the repository root. The owner copies them to
their own one.

**Structure Decision**: a new package `watch`. It may use `workflows` (ranking), `mcp`, `llm`, `persistence` and `observability`. Nothing
depends on it: the chat page gets app messages from `run`, like every other message.

## Delivery order

| Ticket | Delivers | Works without the next one |
|---|---|---|
| CDL-47, first part | V13, list and state, the signals, the check, urgent messages, notices, catch-up | Yes: messages are in the chat after a reload |
| CDL-47, second part | The hourly message; the page asks for new messages and marks them | Yes: a question about an app message is treated as a new request |
| CDL-49 | App messages in the context of the next message; Reply button | The end of this spec |

## Risks

| Risk | Answer |
|---|---|
| Taking the ranking out of `BriefWorkflow` breaks the brief | The existing tests of the brief must pass unchanged |
| A stop between two steps reports an email twice or never | Message, sources and state of the emails are saved in one transaction; a test stops the app before and after each step |
| Many app messages push the user's own messages out of the context and the page | The context counts them separately; the page loads 100 messages instead of 50 |
| The setup in Google Cloud is wrong | One notice in the chat names the step that failed; the runbook has the steps |
| Gmail's search does not know an email yet when its signal arrives | A check that finds nothing looks once more after 10 seconds |
| A signal is lost | Accepted by the owner; the next signal finds the email, because the search goes on from the last check |
| Listener or timer runs in tests or in the evaluation programs | Both exist only when `app.watch.enabled` is true. Tests set it to false and call the check with a time of their own; the evaluation does not load it |
| Cost while nobody looks | No new email means no model call; each run keeps its limits; one variable turns the watch off |

## Complexity Tracking

No violations.
