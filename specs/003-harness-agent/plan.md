# Implementation Plan: Bounded agent with guardrails and resume

**Branch**: `003-harness-agent` (spec name; work is on `main`) | **Date**: 2026-12-26 | **Spec**: [spec.md](./spec.md)

## Summary

Code receives each message, loads its conversation, and only then asks the model to describe the message. `PolicyEngine`
selects the path for each message: a new path answers from saved details, and the single agent opens emails and combines
sources in a bounded loop. `ToolExecutor` asks a fixed permission list before every action. Each finished step is saved, so
that an interrupted run can be replayed without asking the model again. Built in four tickets, each usable on its own:
CDL-52, CDL-15, CDL-17, CDL-31.

## Technical Context

**Language/Version**: Java 21, TypeScript

**Primary Dependencies**: Spring Boot 4, MCP Java SDK, Next.js 16; nothing new

**Storage**: PostgreSQL, migrations `V4`, `V5` and `V8` (`V6` and `V7` belong to spec 004); a progress file outside version control

**Testing**: JUnit; whole runs over HTTP with stand-ins for Google and the model, Testcontainers for the database; Node tests
for the chat rules; opt-in tests with the real model and made-up mail

**Target Platform**: local Windows PC, one backend process

**Project Type**: web application

**Performance Goals**: a question about saved details needs two model calls and no call to Google

**Constraints**: 20 steps, 140 s, 50,000 tokens, 0.02 US dollars, 2 reads at once, 5 reads per step; history space 12,000
tokens; private text only goes to providers that keep nothing

**Scale/Scope**: one user; 5 exchanges and 30 items of context

## Constitution Check

Checked before research and again after design: **pass, no exceptions**.

| Principle | How the design meets it |
|---|---|
| I. Simplest pattern | Saved details, then one read, then the agent. The agent runs only when the next read depends on what was found |
| II. Backend decides | The model describes and proposes. `PolicyEngine` selects, `ToolPolicy` permits, and both reasons are recorded |
| III. Determinism | Every answer follows a schema with one correction. One budget covers steps, time, tokens, cost and branches. Repetition stops the run |
| IV. Evidence | Answers name items read in this run, or saved details of the same conversation with their time of reading. Questions about the present read again |
| V. Defence in depth | Labels instead of IDs, permission list, completion check, limits and trace work without the prompt. Earlier replies are escaped data |
| VI. Evaluation | Tests for every exit, limit and stop reason; new routing cases in two languages; comparison with the direct lookup in CDL-34 |
| Non-negotiable controls | Read-only tools; no approval can be given yet, so nothing changes; email text that was read is never saved; five statuses |

## Project Structure

### Documentation (this feature)

```text
specs/003-harness-agent/
├── plan.md, research.md, data-model.md, quickstart.md, tasks.md
├── checklists/requirements.md
└── contracts/rest-api.md, mcp-tools.md, request-analysis-v2.md, agent-loop.md
```

### Source Code (repository root)

```text
backend/src/main/java/com/claudeduet/
├── conversation/          new, CDL-52: ConversationService, ConversationContext, KnownItem
├── persistence/           CDL-52: Conversation, Evidence with repositories; Run, RoutePattern. CDL-31: RunStep
├── routing/               CDL-52: RequestAnalysis, RequestAnalyzer (v2), PolicyEngine, RunService
├── grounding/             CDL-52: EntryAnswerer (taken out of DirectLookup), ContextAnswer, FoundEntries
│                          CDL-15: ReadItems (labels, sources). CDL-17: CompletionCheck
├── harness/               CDL-52: Outcome, DirectLookup. CDL-15: AgentLoop, AgentTools, RepeatCheck
│                          CDL-31: StepLog, ActiveRuns, ResumeService, Planner, History, ProgressFile
├── llm/                   CDL-15: ModelClient, OpenRouterClient (tools), RunBudget, RunBudgets, CheckedCall
├── connectors/            CDL-52: GmailQuery, GmailConnector (mailbox). CDL-15: EvidenceRecord (10,000 characters)
├── mcp/                   CDL-52: ToolDefinitions (mailbox). CDL-15: ToolPolicy. CDL-17: ToolExecutor asks it
├── observability/         CDL-15: step number and AGENT spans
└── api/                   CDL-52: RunController, ConversationController. CDL-31: resume
backend/src/main/resources/
├── db/migration/          V4__conversation.sql, V5__ask_decision.sql, V8__run_step.sql
└── prompts/               request-analysis/v2, lookup-arguments/v2, agent-step/v1, agent-answer/v1, agent-plan/v1, agent-summary/v1
frontend/                  lib/conversation.ts, components/Chat.tsx, app/actions.ts, app/chat/page.tsx
evaluation/                cases/route.json, compaction/ (made-up sample)
docs/                      ADR 0004, 03 to 09, mcp.md, class-notes/
```

**Structure Decision**: `conversation` is a new package because it lives longer than a run. Everything that belongs to one
run stays in `harness` and `routing`.

## Order and risks

| Ticket | Usable result | Largest risk | Answer to it |
|---|---|---|---|
| CDL-52 | Asking on, reload, question for the source | The new description breaks routing cases that work | v1 stays; all cases run before the switch |
| CDL-15 | Questions that need several reads | Solar Mini chooses tools badly, or refuses a schema next to tools | Live test first; `upstage/solar-pro4` or plain prompts as fallback |
| CDL-17 | Fixed permission list and completion check | A caller goes around the list | The check sits in `ToolExecutor`, the only way to a tool |
| CDL-31 | Restart icon, plan, shorter history | Replay takes another way than the first time | Saved answers, saved values and a fixed "now" |

## Complexity Tracking

No violations.
