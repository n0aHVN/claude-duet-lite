# Architecture

Status: Built up to CDL-58, and the email watch (CDL-47). Memory and replies to app messages (CDL-49) are planned. Decisions: [adr/](adr/).

## Context
```mermaid
flowchart LR
  U[User] --> FE[Next.js] --> BE[Spring Boot backend]
  BE --> OR[OpenRouter]
  BE --> G[Gmail and Calendar APIs]
  BE --> DB[(PostgreSQL)]
```

## Request flow
```mermaid
flowchart TD
  R[Message from the chat] --> C[Conversation service: save, load exchanges and known items]
  T0[Schedule] --> W
  B[Restart icon or approval button] --> H2[Its own action, no model]
  C --> A[Analyzer: a model describes the message]
  A --> P[Backend policy engine]
  P --> K[Answer from the conversation]
  P --> W[Workflow]
  P --> S[Single agent]
  P --> M[Orchestrator + 2 workers]
  P --> X[Direct tool / clarify / deny]
  W -->|email written| H[Card: the user approves] --> D[Send the reply or new email, or create the calendar event]
  D --> T
  W & S & M --> T[Tool executor and MCP]
  K & X & W & S & M --> V[Evidence validation and completion gate]
  V --> O[Result with citations]
```
Code receives every message and loads the conversation first; the model is one step that code calls ([ADR 0010](adr/0010-conversation-first.md)). Built today: conversation service, analyzer, policy engine, answer from the conversation, direct tool, daily brief workflow, single agent, review by two workers, approved replies, approved new emails and approved calendar events.

## Diagrams
Open the HTML files in a browser. In the module, class and sequence diagrams, a click on a box leads to its source code on GitHub.

| Question | Diagram |
|---|---|
| Which parts are there, and what is still planned? | [System architecture](diagrams/duetmini-target-architecture.html) |
| Which package uses which? | [Modules](diagrams/duetmini-modules.html) |
| Which classes handle a message? | [Classes: message](diagrams/duetmini-classes-message.html) |
| Which classes call tools and models? | [Classes: tools and models](diagrams/duetmini-classes-tools.html) |
| What happens after a question and its follow-up? | [Sequence: message](diagrams/duetmini-sequence-message.html) |
| How does the agent work, and what happens after an interruption? | [Sequence: agent](diagrams/duetmini-sequence-agent.html) |
| How do two workers review emails and calendar? | [Sequence: review](diagrams/duetmini-sequence-review.html) |
| How is a reply approved and sent once? | [Sequence: approval](diagrams/duetmini-sequence-approval.html) |
| How does a meeting in an email become an event? | [Sequence: event](diagrams/duetmini-sequence-event.html) |
| How does the app report new email by itself? | [Sequence: email watch](diagrams/duetmini-sequence-watch.html) |
| Which stages has the daily brief? | [Daily brief workflow](diagrams/daily-brief-workflow.md) |

The Harness wraps every runtime: permissions, hooks, budgets, retries, state and traces.
Every model call also passes the off switch (CDL-35). Each finished step is saved in `run_step`. When the user continues an interrupted run, code executes it again from the top: saved model answers are used again, reads are repeated. The agent plans its reads first, and its history is shortened at 75% of its space (CDL-31).

## New email to a typed address (CDL-56)
```mermaid
flowchart LR
  U[Messages of the user] --> M[Model writes subject and text] --> A[Code selects the address that the user typed]
  A -->|none or several| Q[Ask the user]
  A -->|one| C[Approval card] -->|approve| K[Code checks the address again] --> S[Send once]
```
The model gets only messages that the user wrote: no email, event or answer of the app. So nothing from the mailbox can get into a new email.

## From email or message to calendar event (CDL-29, CDL-58, CDL-57)
```mermaid
flowchart LR
  E[Daily Brief or a request in the chat] --> F[Find meeting: title, date, time]
  O[Event that the user describes in the chat] --> F
  F --> C{Values valid and not in calendar?}
  C -->|unclear| Q[Ask the user]
  C -->|already there| N[Nothing to do]
  C -->|yes| A[Approval card]
  A -->|approve| G[Create event once]
  A -->|deny or expire| X[No event]
```
Everything up to the approval card is automatic. The email's text can never skip the card. One card can list up to 5 meetings. When an email says that a meeting was moved, code finds the event and the card shows its old and new time (CDL-57, see below).

The model only reads the meeting out of the email (`MeetingReader`), and each date, time and title must stand in the email or in the user's message. Code checks the values, reads the calendar and leaves out what is there already (`MeetingProposals`). After the approval code reads the calendar once more and creates each event with an ID that it chose itself, so a second request cannot create it twice (`EventMaker`).

**Moving an event** (CDL-57): `EventToMove` looks for the event with the title and the old time of the email: on the old day, or by the words of the title in the next year. Exactly one that the user created, without guests and not repeated, goes on the card with its old and new time. Several: the app asks which one, and code matches the answer by day and time. None: a new event is proposed. One that must not be moved: the app only names both times. After the approval only start and end are changed, and only if the event is still in the version that the card showed.

An event that the user describes in the chat (`OwnEventWorkflow`, CDL-58) uses the same check, card and approval. The model that reads it (`OwnEventReader`) gets only messages that the user typed, so no email can start or change such an event. Without a day, a time and an email in the message, the app looks for a fitting email first. A correction in the chat makes a new card, which replaces the old one.

## Daily brief (CDL-16)
Five fixed stages: read, facts, rank, write, check. Code does the facts and the check; the model ranks and writes. Picture with all
checks and exits: [daily brief workflow](diagrams/daily-brief-workflow.md).

## Email watch (CDL-47)
```mermaid
flowchart LR
  T[Gmail signal through Pub/Sub] --> R[Read new email]
  R -->|nothing new| N[Stop, no model call]
  R --> C[Rank each email once]
  C -->|high| L[Read again from Gmail] --> M[Chat message now]
  C -->|normal, low, unknown| W[Wait]
  H[Timer, 1 hour] --> D[Read waiting email again] --> S[One chat message]
  W -.-> H
```
A fixed workflow: the model ranks and writes the hourly message, code decides what is reported and when. Reads go through `ToolExecutor`.

- Gmail signals a change in the inbox, and the app looks at once ([ADR 0016](adr/0016-gmail-signals-through-pubsub.md)). Nothing in the signal is used. There is no regular check as a fallback.
- Every check that calls the model, and every message, is a `run` with a `schedule_key`, so its cost and trace are recorded. A check that found nothing urgent is not shown in the chat, and one without new email leaves no run.
- The key, such as `email-digest:2027-01-07T12:00`, is unique per user, so a period never runs twice. A failed period is not repeated; its email goes into the next hourly message.
- After the app was off, the first check looks at most 24 hours back and reports only the urgent email, in one message.
- A signal or the timer starts these workflows. They are not in the list that the router can choose from.
- Text and priority come from the kept emails ([ADR 0011](adr/0011-keep-email-text.md), CDL-53). Gmail is asked whether an email still exists before a message is written, so deleted email is left out.
- A message belongs to the latest conversation of the user, or starts one. The user can then ask on about it (CDL-49).
- The chat page asks for new messages every 5 seconds while it is visible, through a route handler of Next.js. Server functions wait for each other, so a long reply would hold the question back.
- Code: package `watch`. `SignalListener` waits for signals, `EmailWatch` does one check, `UpdateTimer` and `HourlyUpdate` write the hourly message, `AppMessages` saves message, sources and state of the emails in one transaction. A lock lets only one of them work at a time.
- A message names at most 20 urgent emails; more of them come in the next one at once.

**Meeting email (idea, CDL-51).** One more branch of the same check, with fixed steps:

1. The classification marks an email that announces a meeting.
2. The app loads the Skill `meeting-proposal`. Code loads it by name; the model does not choose it here.
3. The model pulls out title, date, time and time zone. Code checks the values.
4. Code reads the calendar for that time through `ToolExecutor` and compares the times: free, overlap or already there.
5. The model writes the question with the Skill; code adds the overlapping events and the source.
6. Create goes to the approval step of CDL-29. Skip ends it.

The Skill explains the procedure and what counts as a clash. It never decides that a time is free, reads the calendar or creates an event.

## Module boundaries
Packages under `com.claudeduet`:

| Package | Responsibility | May not |
|---|---|---|
| `api` | REST | contain business rules |
| `conversation` | receive messages, keep conversations and their known items | select the path, call tools or Google |
| `routing` | analyze and select mode | execute tools |
| `workflows`, `agent`, `orchestrator`, `watch` | runtime patterns; `watch` starts itself and only reads email | call Google APIs directly |
| `harness` | decide `ALLOW`, `ASK` or `DENY`, run tools through `mcp`, enforce limits | be bypassed |
| `mcp` | the tools and the one checked way to call them (`ToolExecutor`) | be bypassed, or let a model choose the user |
| `approval` | keep the cards that wait for the user, send an approved email or create approved events once | choose a recipient, call a model, send or create again |
| `connectors.*` | read from Google, send an approved email, create an approved event | be called except by a tool |
| `rag` (idea, CDL-30) | split, index and search project documents | answer questions or call Google |
| `memory` (new, CDL-37) | important senders per user | be written from email text alone |
| `llm` | model calls; settings choose the model for each kind of work ([ADR 0009](adr/0009-model-per-task.md)) | run tools |
| `skills` | find, check, choose and load written procedures | grant permissions or run tools |
| `security`, `grounding` | sign-in and keys, evidence | trust model output |
| `persistence`, `observability`, `evaluation`, `common` | support | |

## Routing contract
The analyzer returns an assessment, never a plan:

```json
{
  "intent": "MEETING_INVESTIGATION",
  "required_capabilities": ["gmail", "calendar"],
  "subtasks": [{ "name": "find the event", "capability": "calendar", "independent": false }],
  "known_workflow": "none",
  "requires_dynamic_execution": true,
  "separate_requests": 1,
  "question": "none",
  "recommended_pattern": "SINGLE_AGENT",
  "confidence": 0.91
}
```

Policy order: deny if never allowed → ask if unclear, mixed or below 0.7 confidence → answer from the conversation if the saved details suffice, unless the message asks for a new review → registered workflow → multi-agent if eligible → direct tool for a single read → single agent. Built in `PolicyEngine` (CDL-14); every pattern has a runtime since CDL-23. Multi-agent needs one independent part for Gmail and one for the calendar, 90,000 free tokens and 125 s; otherwise the single agent does the work. CDL-20 measures the 0.7 limit. Field rules: [request analysis](../specs/002-prompts-routing/contracts/request-analysis.md).

Six more fields say how the message belongs to the conversation (CDL-52, [contract](../specs/003-harness-agent/contracts/request-analysis-v2.md), [examples since v3](../specs/003-harness-agent/contracts/request-analysis-v3.md), workflow `urgent-emails` since [v4](../specs/004-daily-brief-skills/contracts/daily-brief.md)):

| Field | Says | Used by code |
|---|---|---|
| `relation` | new, answer or follow-up | A new message is handled without the earlier exchanges |
| `refers_to` | the items that it means, as labels such as `S1`, never a Google ID | Each label must be known in this conversation |
| `vague_reference` | it only points at one item, such as "that email" | When the last reply named several of that kind, the app asks which one |
| `details` | what it asks about these items | All saved → no read. Text or anything else → the agent opens it by its label |
| `present_state` | it asks how things are now | A new read, never the saved details |
| `source_clear` | it shows where to look | A lookup without a source is asked back |

When the saved details turn out not to answer the message, the run goes on with the agent. The last decision is the one that is saved.

## Simple lookup
Built in `harness` (CDL-44). `DIRECT_TOOL` answers a question that needs one read of one source, without a loop.

| Step | Who | What |
|---|---|---|
| 1 | Code | Chooses the tool from the source: `gmail_search_messages` or `calendar_list_events` |
| 2 | Model | Fills in search values only; code checks them. Without a period: the last 7 days of email, the next 7 days of the calendar |
| 3 | Code | Calls the tool once through `ToolExecutor` |
| 4 | Model | Writes a short answer and names the entries it used |
| 5 | Code | Checks that these entries were read, then adds the source lines |

After the read no step can call a tool, so text in an email cannot start another one. The lookup sees only the beginning
of each email; a question that needs a second read belongs to the agent. Outcomes and texts:
[lookup contract](../specs/013-simple-lookup/contracts/lookup.md).

## Single agent
Built in `harness` (CDL-15). `SINGLE_AGENT` answers a question that needs several reads, such as a search and then a whole email.

1. The model gets the question, the tool list and the results so far, and asks for reads. Code checks and runs them, at most 2 at once.
2. This repeats until the model needs no more reads or code stops it.
3. The model writes the answer as JSON and names its sources by label. Code checks the labels and chooses the status.

| Limit of one question | Value |
|---|---|
| Steps (answers of the model in the agent) | 20 |
| Tokens of all model calls | 50,000; a review 100,000 (`app.review.max-tokens`) |
| Cost | 0.02 US dollars |
| Time | 140 s |
| Reads in one step, at the same time | 5, 2 |
| Text of one opened email | 10,000 characters |

It also stops when the same read comes back for the third time, or in the pattern A, B, A, without anything new. The settings are
`app.agent.*` and `app.run.*`. Every exit: [agent loop](../specs/003-harness-agent/contracts/agent-loop.md). Why our own loop:
[ADR 0004](adr/0004-custom-java-harness.md).

## When a model call fails
Built in `llm` (CDL-45). One class repeats model calls: `BudgetedCall`. Reads from Google have their own limits in `GoogleCalls`.

| Case | What happens |
|---|---|
| Too many requests, provider not available, timeout | At most 3 more tries for one call and 4 for one run, after growing random waits or the wait that the provider asks for |
| Not configured, rejected, refused, cut off | Reported at once |
| Answer breaks the schema or a rule | One correction with the list of errors; this is not a retry |
| 5 temporary failures in a row | The model is not called for 30 s (circuit breaker), then one trial call decides. Other models are not affected |
| The next call may not end within 140 s of the start of the run | It is not started; the run ends `LIMIT_REACHED`, `OUT_OF_TIME` |

A failed call never moves to another model ([ADR 0009](adr/0009-model-per-task.md)). The settings are the `app.llm.*` lines in
`application.properties`; the run limit must stay below the 150 s that the chat page waits. Details:
[settings and trace](../specs/012-reliable-model-calls/contracts/settings-and-trace.md).

## Multi-agent review
Built in `orchestrator` (CDL-23). `MULTI_AGENT` answers a request to look at emails and calendar separately and to compare them.

| Step | Who | What |
|---|---|---|
| 1 | Model | Reads topic, days and language from the request. Without days: the last 7 days of email, the next 7 days of the calendar |
| 2 | Code | Writes one brief for each worker and starts both |
| 3 | Workers | Read and return checked findings |
| 4 | Model | Says which findings are about the same meeting and whether they agree, with labels and fixed words only |
| 5 | Code | Writes the report, with both sides of each disagreement, their sources and dates. It never chooses a side |

When one worker fails or reaches a limit, the report shows what the other one found, ends as `PARTIAL` and does not say that nothing disagrees.
Every end: [review contract](../specs/006-multi-agent/contracts/review.md).

## Worker contracts
| Worker | Tools | Returns |
|---|---|---|
| Email (in `agent`, CDL-21) | `gmail_search_messages`, `gmail_get_message` | checked findings with sources and quotes, what was not read, status |
| Calendar (in `agent`, CDL-22) | `calendar_list_events` | the same; each finding has exactly one event |
| `ReviewOrchestrator` (runs both, CDL-22; report, CDL-23) | none | one report, both sides of a disagreement, status |

A worker gets a brief with seven parts: goal, scope, input, tools, output, budget and stop rule. It never sees the message of the user or
the conversation. Code makes the first reads, the model may ask for more, then it writes at most 10 findings (30 for events).

| Limit | Email Worker | Calendar Worker |
|---|---|---|
| Steps, tokens, cost; they also count in the run | 6, 60,000, 0.012 US dollars | 3, 20,000, 0.004 US dollars |
| Time | 60 s; no new step after 45 s | the same |
| Listed | 10 of each date without a topic, 20 with a topic | 20 of each date, 50 in all |
| Opened | 10, of each the first 3,000 characters are shown | nothing to open |

Both workers start together and never wait for each other. After 60 s the orchestrator closes the share of a late worker: it counts as failed, and
its answer is ignored and not saved.

Its output is untrusted: `FindingCheck` drops a finding with a source that the worker did not read, or with an opened email and no words that
are really in it. Details: [worker contract](../specs/006-multi-agent/contracts/worker.md),
[ADR 0012](adr/0012-two-workers.md).

## Deployment
Local only. Today Docker Compose runs PostgreSQL; backend and frontend run on the host (app containers: CDL-27).
