# Backlog

Jira-style tickets for the whole project. No Jira instance is used; this file is the source of truth for status.
Capacity: 20 days × 2 h = **40 h**. CDL-29 (2 h) is a stretch ticket on top of that. Status: `To Do`, `In Progress`, `Done`.

## Summary

| ID | Type | Title | Epic | Pri | Est (h) | Day | Status |
|---|---|---|---|---|---:|---:|---|
| CDL-7 | Task | Project setup and documentation | CDL-1 | P0 | 2 | 1 | Done |
| CDL-8 | Task | Google OAuth and persistence | CDL-1 | P0 | 2 | 2 | Done |
| CDL-9 | Task | Gmail read connector | CDL-2 | P0 | 2 | 3 | To Do |
| CDL-10 | Story | US-03 Review upcoming meetings | CDL-2 | P0 | 2 | 4 | To Do |
| CDL-11 | Task | MCP server, client and tool contracts | CDL-2 | P0 | 2 | 5 | To Do |
| CDL-12 | Task | Prompts and routing contract | CDL-3 | P0 | 2 | 6 | To Do |
| CDL-13 | Task | `morning-brief` Skill | CDL-4 | P0 | 2 | 7 | To Do |
| CDL-14 | Story | US-06 Route to the right pattern | CDL-3 | P0 | 2 | 8 | To Do |
| CDL-15 | Task | Harness and meeting-investigation agent | CDL-4 | P0 | 2 | 9 | To Do |
| CDL-16 | Story | US-01 Daily brief | CDL-4 | P0 | 2 | 10 | To Do |
| CDL-17 | Task | Permission guardrails | CDL-5 | P0 | 2 | 11 | To Do |
| CDL-18 | Task | Grounding and source inspection | CDL-5 | P0 | 1 | 12 | To Do |
| CDL-19 | Story | US-02 Email priority | CDL-4 | P0 | 1 | 12 | To Do |
| CDL-20 | Task | Evaluation dataset and baseline | CDL-6 | P0 | 2 | 13 | To Do |
| CDL-21 | Task | Email Worker | CDL-4 | P1 | 2 | 14 | To Do |
| CDL-22 | Task | Calendar Worker | CDL-4 | P1 | 2 | 15 | To Do |
| CDL-23 | Story | US-07 Multi-agent review | CDL-4 | P1 | 2 | 16 | To Do |
| CDL-24 | Story | US-04 Draft a reply with approval | CDL-5 | P1 | 2 | 17 | To Do |
| CDL-25 | Task | Gateway hardening and failure injection | CDL-6 | P0 | 2 | 18 | To Do |
| CDL-26 | Story | US-05 Inspect execution (UI) | CDL-6 | P1 | 1.5 | 19 | To Do |
| CDL-27 | Task | Local deployment and schedule | CDL-6 | P1 | 0.5 | 19 | To Do |
| CDL-28 | Task | Final evaluation and demo | CDL-6 | P0 | 2 | 20 | To Do |
| CDL-29 | Story | US-08 Create a calendar event with approval | CDL-5 | P2 | 2 | Stretch, after CDL-24 | To Do |

## Epics

| ID | Epic | Days |
|---|---|---|
| CDL-1 | Foundation | 1–2 |
| CDL-2 | Connectors and tools | 3–5 |
| CDL-3 | Routing | 6, 8 |
| CDL-4 | Execution patterns | 7, 9–10, 12, 14–16 |
| CDL-5 | Safety and grounding | 11–12, 17 |
| CDL-6 | Evaluation and delivery | 13, 18–20 |

## Tickets

### CDL-7 Project setup and documentation
Depends on: none. Repository, backend and frontend skeletons, database, documents, Spec Kit.
- [x] Backend build and test pass; health endpoint returns `UP`
- [x] Frontend shows backend status
- [x] Documents, ADRs and backlog committed

### CDL-8 Google OAuth and persistence
Depends on: CDL-7. OAuth flow, token storage, Flyway tables for user, run and audit.
- [x] A local user can authenticate with Google
- [x] Tokens are encrypted at rest and never logged or put in prompts

### CDL-9 Gmail read connector
Depends on: CDL-8. Bounded search and get, normalized to evidence records.
- [ ] Mocked tests pass; one live read succeeds
- [ ] Result count and excerpt length are capped

### CDL-10 US-03 Review upcoming meetings
Depends on: CDL-8. Calendar event listing normalized to evidence.
- [ ] Names, times and attendees come only from Calendar results
- [ ] Missing fields are marked, not guessed
- [ ] Mocked tests pass; one live read succeeds

### CDL-11 MCP server, client and tool contracts
Depends on: CDL-9, CDL-10. Local MCP server exposing the read tools.
- [ ] Each tool has a typed schema and actionable errors
- [ ] Invalid arguments are rejected; a protocol trace is saved

### CDL-12 Prompts and routing contract
Depends on: CDL-7. Versioned prompts, OpenRouter client, typed analyzer response.
- [ ] Output is validated; at most one correction retry
- [ ] Model ID and prompt version are recorded

### CDL-13 `morning-brief` Skill
Depends on: CDL-12. Procedure, priority rubric, missing-data behaviour, output format.
- [ ] `SKILL.md` is valid and loaded on demand
- [ ] Should-trigger and should-not-trigger cases pass

### CDL-14 US-06 Route to the right pattern
Depends on: CDL-12. Policy engine and workflow registry.
- [ ] Labelled cases cover workflow, single agent, multi-agent, direct tool, clarification
- [ ] Each run records recommended pattern, selected pattern and reason
- [ ] Low confidence never starts a complex path

### CDL-15 Harness and meeting-investigation agent
Depends on: CDL-11, CDL-14. Bounded loop with budgets and stop conditions.
- [ ] Turn, time, token and repeated-call limits are enforced
- [ ] One investigation runs end to end with a trace

### CDL-16 US-01 Daily brief
Depends on: CDL-13, CDL-15. Deterministic pipeline with stage contracts and run state.
- [ ] Brief uses both sources and cites source IDs
- [ ] One connector failing gives `PARTIAL` naming the source

### CDL-17 Permission guardrails
Depends on: CDL-15. `ALLOW`/`ASK`/`DENY` matrix, pre-tool hook, audit, completion gate.
- [ ] Unauthorized calls are blocked in code and audited

### CDL-18 Grounding and source inspection
Depends on: CDL-16. Evidence IDs, citation validator, abstention states.
- [ ] Unknown or unauthorized citation IDs are rejected
- [ ] A source's metadata and excerpt can be opened

### CDL-19 US-02 Email priority
Depends on: CDL-18.
- [ ] Each classification has a source and short reason
- [ ] Weak evidence is marked uncertain

### CDL-20 Evaluation dataset and baseline
Depends on: CDL-16.
- [ ] ≥20 labelled cases, ≥10% unanswerable, with a holdout set
- [ ] Includes injection and connector-failure cases

### CDL-21 Email Worker
Depends on: CDL-15, CDL-18.
- [ ] Isolated context and Gmail-only tools
- [ ] Parent validates evidence in the output

### CDL-22 Calendar Worker
Depends on: CDL-21.
- [ ] Calendar-only tools; runs concurrently with the Email Worker

### CDL-23 US-07 Multi-agent review
Depends on: CDL-21, CDL-22. Orchestrator, shared budget, reconciliation.
- [ ] Disagreements are surfaced
- [ ] One failed worker gives a partial result

### CDL-24 US-04 Draft a reply with approval
Depends on: CDL-17.
- [ ] Draft is created only after approval of the exact action
- [ ] Approval is bound to user, task, fingerprint and expiry
- [ ] Sending is not exposed and is denied by policy

### CDL-25 Gateway hardening and failure injection
Depends on: CDL-20, CDL-23, CDL-24.
- [ ] Duplicate call, timeout/429, bad output, injection and denial tests pass
- [ ] One RCA with a regression test

### CDL-26 US-05 Inspect execution (UI)
Depends on: CDL-16, CDL-24. See [UI design](07-ui-design.md).
- [ ] Each run shows trace ID, terminal status, sanitized tool calls and stop reason
- [ ] Brief, approval card and run history are usable

### CDL-27 Local deployment and schedule
Depends on: CDL-26.
- [ ] Docker Compose starts all services
- [ ] 08:00 schedule triggers the same workflow (drop first if unstable)

### CDL-28 Final evaluation and demo
Depends on: CDL-25.
- [ ] Gateway matrix filled with evidence
- [ ] Baseline vs multi-agent quality, cost and latency reported
- [ ] Demo script or recording ready

### CDL-29 US-08 Create a calendar event with approval
Depends on: CDL-10, CDL-24. Reuses the CDL-24 approval step. See [ADR 0006](adr/0006-calendar-event-creation.md).
- [ ] An event is created only after approval of its exact title, time, time zone, location and description
- [ ] Approval is bound to user, task, fingerprint and expiry; creation is never retried automatically
- [ ] No attendees or invitations; changing and deleting events is not exposed and is denied by policy
