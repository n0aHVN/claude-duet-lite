# Architecture

Status: Planned, except sign-in and storage (CDL-8). Decisions: [adr/](adr/).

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
  R[Request or schedule] --> A[Intent and complexity analyzer]
  A --> P[Backend policy engine]
  P --> W[Workflow]
  P --> S[Single agent]
  P --> M[Orchestrator + 2 workers]
  P --> X[Direct tool / clarify / deny]
  W & S & M --> T[Tool executor and MCP]
  W & S & M --> V[Evidence validation and completion gate]
  V --> O[Result with citations]
  V -->|draft or event requested| H[User approval] --> D[Create Gmail draft or calendar event]
```
The Harness wraps every runtime: permissions, hooks, budgets, retries, state and traces.
Every model call also passes the off switch (CDL-35). Each finished step is saved, so a stopped run can continue (CDL-31).

## From email to calendar event (CDL-29)
```mermaid
flowchart LR
  E[Daily Brief reads email] --> F[Find meeting: title, date, time]
  F --> C{Values valid and not in calendar?}
  C -->|unclear| Q[Ask the user]
  C -->|already there| N[Nothing to do]
  C -->|yes| A[Approval card]
  A -->|approve| G[Create event once]
  A -->|deny or expire| X[No event]
```
Everything up to the approval card is automatic. The email's text can never skip the card.

## Module boundaries
Packages under `com.claudeduet`:

| Package | Responsibility | May not |
|---|---|---|
| `api` | REST | contain business rules |
| `routing` | analyze and select mode | execute tools |
| `workflows`, `agent`, `orchestrator` | runtime patterns | call Google APIs directly |
| `harness` | authorize and execute tools, enforce limits | be bypassed |
| `mcp`, `connectors.*` | external access | decide permissions |
| `rag` (new, CDL-30) | split, index and search project documents | answer questions or call Google |
| `memory` (new, CDL-37) | important senders per user | be written from email text alone |
| `llm` | model calls; settings choose the model for each kind of work ([ADR 0009](adr/0009-model-per-task.md)) | run tools |
| `skills` | find, check, choose and load written procedures | grant permissions or run tools |
| `security`, `grounding` | approval, evidence | trust model output |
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

Policy order: deny if never allowed → ask if unclear, mixed or below 0.7 confidence → registered workflow → multi-agent if eligible → direct tool for a single read → single agent. Built in `PolicyEngine` (CDL-14). A selected pattern that is not built yet ends the run as `FAILED` with `PATTERN_NOT_AVAILABLE`. CDL-20 measures the 0.7 limit. Field rules: [request analysis](../specs/002-prompts-routing/contracts/request-analysis.md).

## Worker contracts
| Worker | Tools | Returns |
|---|---|---|
| Email | `gmail_search_messages`, `gmail_get_message` | findings, source IDs, excerpts, uncertainty |
| Calendar | `calendar_list_events` | events, source IDs, missing fields |
| Orchestrator | none that write | reconciled report, conflicts, status |

Each worker has its own timeout and step limit. Its output is untrusted: the parent checks every source ID.

## Deployment
Local only. Today Docker Compose runs PostgreSQL; backend and frontend run on the host (app containers: CDL-27).
