# Implementation Plan: Multi-agent Review

**Branch**: `006-multi-agent` (spec name; work is on `dev`) | **Date**: 2026-12-29 | **Spec**: [spec.md](./spec.md) |
**Decision**: [ADR 0012](../../docs/adr/0012-two-workers.md)

## Summary

When a request has one independent part for emails and one for the calendar, code starts a review. A short model call reads topic and
period from the request; code fills in the defaults and writes one brief for each worker. Both workers run at the same time in the same
small loop: code does the reads named in the brief, the model may ask for more within its own tools, then it returns findings. Code
drops every finding whose source or quoted words it cannot find. One more model call only pairs findings that speak about the same
meeting. Code writes the report from checked findings, so no free text of a model reaches the user without a source.

## Technical Context

**Language/Version**: Java 21; TypeScript for the page

**Primary Dependencies**: only what exists. No new dependency.

**Storage**: PostgreSQL, no migration. Workers and disagreements are rows in `span`; saved steps stay in `run_step`.

**Testing**: JUnit with a fake Google and a fake model, Testcontainers, Node's test runner. One comparison with a real model and made-up
data; one hand test in the chat.

**Performance Goals**: with two equally slow workers less than 1.5 times the time of one (SC-003)

**Constraints**: a review has 100,000 tokens, 0.02 USD, 20 steps and 140 s. All other requests keep 50,000 tokens.

**Scale/Scope**: one user, two workers, one level. 20 emails with a topic, 10 of each day without one, 10 opened, 50 events.

No open questions: the owner answered them in the clarification session.

## Constitution Check

Checked before research and again after design: **pass, no exceptions**.

| Principle | How the design meets it |
|---|---|
| I. Simplest pattern | Workers only for two independent parts with both workers and budget; exactly two, one level, no recursive delegation. Everything else runs as today |
| II. Backend decides | The policy engine selects the path and code sets the higher limit. Tools are bound to the worker in the tool policy |
| III. Determinism | Briefs come from code; every output has a schema and one correction; shares and time limits end each worker |
| IV. Evidence | A finding counts only with a source of this worker; the report is built from checked findings; a failed worker is named |
| V. Defence in depth | Own context, own tool list, policy check, schema, evidence check, data marked as data, records |
| VI. Evaluation | Labelled routing cases, tests of every failure, comparison with the single agent on the same reviews and with the same model |
| Non-negotiables | Reads only; records hold counts and codes, no content; explicit end states; test data is made up |

## Source Code

```text
backend/src/main/java/com/claudeduet/
├── agent/              new: WorkerBrief, Finding, WorkerResult, FindingCheck, Worker
├── orchestrator/       new: ReviewScope, ScopeReader, FindingPairs, ReviewText, ReviewOrchestrator
├── api/                new: WorkerResponse; changed: RunController, ConversationController
├── mcp/                changed: ToolPolicy (callers), ToolExecutor, SavedReads
├── llm/                changed: RunBudget (review limits, shares), SavedCalls (scopes), OpenRouterClient (models of the new prompts)
├── harness/            changed: StepLog and ActiveRuns (scopes), AgentTools (list for one caller), Outcome (three reasons)
├── grounding/          changed: ReadItems (limits of a view, one source at a given position), FoundEntries (last change)
├── connectors/calendar/ changed: CalendarConnector (last change of an event)
├── observability/      changed: AuditTrail (worker, disagreement)
└── routing/            changed: PolicyEngine (two different sources), RunService
backend/src/main/resources/prompts/   new: review-scope/v1, worker-step/v1, worker-findings/v1, review-pairs/v1
frontend/               lib/conversation.ts and Chat.tsx: one line for each worker, three stop reasons
evaluation/             cases/route.json: more requests with and without a review
docs/                   ADR 0012, architecture, API, security, test plan, class notes of every class above, diagrams
```

**Structure Decision**: `agent` knows one worker and nothing about the other. `orchestrator` knows both, writes the briefs and the report,
and has no tool of its own. Only `routing` starts the orchestrator.

## Delivery order

| Ticket | Delivers | Works without the next one |
|---|---|---|
| CDL-21 | ADR 0012, briefs, the worker loop, tools bound to a worker, shares of the budget, check of the findings; Email Worker; first token comparison | Yes: it is tested alone, requests still go to the single agent |
| CDL-22 | Calendar Worker, last change of an event, both at the same time, saved steps for each worker | Yes, the same |
| CDL-23 | Scope, pairs, report, routing, partial results, lines in the chat, comparison and diagrams | The review can be used |

## Risks

| Risk | Answer |
|---|---|
| The small model gives weak findings | Measured with 5 made-up reviews; below 70% the wording of the prompts is improved once, then the result is reported as it is |
| The model quotes inexactly and good findings are dropped | White space and quotation marks are ignored in the search; dropped findings are counted by reason, so it is visible |
| The routing model starts a review for dependent steps | The policy needs two different sources; new labelled cases; see spec, Assumptions |
| The first review of a week loads up to 80 emails | Known emails are not loaded again (CDL-53); reading stops in time for the findings |

## Complexity Tracking

None.
