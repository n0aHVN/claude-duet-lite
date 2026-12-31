# Project Summary

Read this first if you are new to the project, as an AI agent or a developer. It says what the project is, what it is built with and where things are. Checked against the code on 27/12/2026.

The rules are in [CLAUDE.md](../CLAUDE.md) and the [constitution](../.specify/memory/constitution.md). They win over this file.

## Overview

Claude Duet Lite is a personal-work assistant for Gmail and Google Calendar. The user writes a request in plain language, in English or Vietnamese. The app chooses the simplest way to handle it and answers with sources.

- **For:** one person who organizes their day through Gmail and Google Calendar.
- **Main result:** a daily brief that ranks emails, shows meetings and conflicts, and cites a source for every claim.
- **Main idea:** the model suggests, the backend decides. Model output never grants a permission or raises a limit.
- **Never:** delete email or events, or invite people. Sending a reply (CDL-55), sending a new email to an address that the user typed (CDL-56), creating an event from an email (CDL-29) or from the user's own message (CDL-58) and moving an own event when an email says that the meeting was moved (CDL-57) need the user's approval.
- **Context:** a training project, run locally only. The demo is on 15/01/2027.

## What works today

| Area | State |
|---|---|
| Google sign-in, encrypted token storage, disconnect | Built |
| Checked model calls: prompt, JSON schema, one correction | Built |
| Routing a request with `POST /api/runs` | Built |
| Skills `morning-brief` (daily brief) and `meeting-investigation` (agent) | Built |
| Reading one email into checked fields | Built, but used only by the evaluation, with made-up emails |
| Evaluation set and model comparison | Built |
| Prompt injection evaluation with Utility and Security scores | Built |
| Home page: backend status and Google connection | Built |
| Chat page `/chat`: send a request, read the reply, path and reason, ask on; the conversation stays after a reload | Built |
| Follow-up questions such as "Who sent it?", answered from saved details | Built |
| Simple lookup: one question, one read of Gmail or Calendar, an answer with sources | Built |
| Agent: a question that needs several reads, such as a search and then a whole email | Built |
| Continue an interrupted question with the restart icon in the chat | Built |
| Gmail connector: search and open emails, send an approved reply or new email | Built. Lookups search, the agent also opens emails |
| Calendar connector: list events, create an approved event | Built |
| MCP tools for these reads, checked and recorded ([how it works](mcp.md)) | Built. Used by lookups and the agent |
| Workflows | Daily brief (CDL-16), urgent emails (CDL-19), reply to an email (CDL-55), new email (CDL-56), event from an email, also moving one (CDL-29, CDL-57), event from the user's own message (CDL-58), email watch that the app starts itself (CDL-47) |
| Review: emails and calendar read separately by two workers, then compared | Built |
| Reply to an email: a card with the text, sent once after approval | Built |
| New email to an address that the user typed: same card, no mailbox content | Built |
| Calendar event from an email, by the brief or on request: a card with up to 5 events, created once after approval | Built |
| Moving events, memory, run screens | Not built |
| Questions about project documents (RAG) | Postponed, an idea in the [backlog](backlog.md#ideas) |

Jira has the current status. This table can be out of date.

## Tech stack

| Part | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.2.1 (Web MVC, Security, Data JPA, Validation, Session JDBC), Maven wrapper |
| Database | PostgreSQL 16 in Docker, Flyway migrations |
| Frontend | Next.js 16.5, React 19, TypeScript 5, Tailwind CSS 4; Node 20.9 or newer |
| Models | OpenRouter, with structured output checked by `json-schema-validator` |
| Sign-in | Google OAuth 2.0: read Gmail and Calendar, send email |
| Tests | JUnit, Testcontainers, and fakes for Google and the model |
| Planning | Jira for status, GitHub Spec Kit for specs |

Settings choose the model, never a request or a model answer:

| Work | Model |
|---|---|
| Choosing the route or the Skill, simple lookups | `anthropic/claude-haiku-5.5` |
| The agent | `upstage/solar-mini-4-5` |
| Everything else, including emails unless `OPENROUTER_MODEL_EMAIL` is set | `nvidia/nemotron-3.5-super-vl:free` |

## How a request runs

```mermaid
flowchart TD
  U["User message"] --> C["RunController: POST /api/runs"]
  C --> V["ConversationService: loads the conversation, saves the run"]
  V --> S["RunService"]
  S --> A["RequestAnalyzer: the model describes the message"]
  A --> P["PolicyEngine: code selects the pattern"]
  P --> Q["CLARIFY: ask the user"]
  P --> D["DENY: refuse"]
  P --> K["ANSWER_FROM_CONTEXT: ContextAnswer uses saved details, no read"]
  P --> L["DIRECT_TOOL: DirectLookup reads one source once"]
  P --> G["SINGLE_AGENT: AgentLoop reads until it can answer or a limit is reached"]
  P --> W["WORKFLOW: BriefWorkflow writes the daily brief in fixed stages"]
  P --> R["MULTI_AGENT: ReviewOrchestrator runs two workers and compares their findings"]
  Q & D & K & L & G & W & R --> E["CompletionCheck: run ends with a status, a reason and a reply"]
```

The model's suggestion, the selected pattern and the reason are saved for every routed run. Each model call is saved with its model, tokens and cost.

Every message is a run of its own. It sends `conversationId`, so the model also sees the last 5 exchanges and the emails or events that they named ([ADR 0010](adr/0010-conversation-first.md)).

## Architecture

One backend application split into packages (a modular monolith), one web frontend and one database. The browser opens the frontend on port 3000. The Next.js server, not the browser, calls the backend on port 8080 and passes on the session cookie, so no CORS is needed. The only exception is the Google sign-in link, which the browser opens on the backend itself. PostgreSQL listens on port 5433.

### Folders

```text
DuetMini/
├── CLAUDE.md             Rules for AI agents
├── docker-compose.yml    PostgreSQL
├── .env.example          Names of the settings (never open .env)
├── .claude/              Project skills, settings and the hook that protects .env
├── .specify/             Spec Kit; the constitution is in memory/
├── backend/              Spring Boot application
│   └── src/
│       ├── main/java/com/claudeduet/     Code, see the packages below
│       ├── main/resources/
│       │   ├── application.properties    Settings and default models
│       │   ├── db/migration/             Flyway: V1 to V4
│       │   ├── prompts/<name>/v1/, v2/   system.md, user.md, schema.json
│       │   └── skills/                   The app's own Skills
│       └── test/java/com/claudeduet/     Tests; fakes are in support/
├── frontend/             Next.js application
│   ├── app/              Pages, styles and server actions
│   ├── components/       Chat, ConnectionCard, BackendStatus
│   ├── lib/api.ts        Calls to the backend, server-side only
│   └── lib/conversation.ts   Rules of the chat page, with tests
├── evaluation/           Made-up cases, model answers and reports
├── specs/                One folder per feature: spec, plan, tasks, contracts
└── docs/                 Documents; decisions are in adr/
```

Two kinds of skills exist. `.claude/skills/` helps agents that develop this project. `backend/src/main/resources/skills/` belongs to the app itself.

### Backend packages

| Package | Responsibility | State |
|---|---|---|
| `api` | REST endpoints, no business rules | Built |
| `routing` | Analyze a request and select the pattern | Built |
| `llm` | Model calls, prompts and output checks | Built |
| `skills` | Find, choose and load the app's Skills | Built |
| `security` | Sign-in, sessions and token encryption | Built |
| `approval` | Cards that wait for the user; sends an approved email or creates approved events once | Built |
| `persistence` | Database entities and repositories | Built |
| `observability` | Record each model call and tool call | Built |
| `evaluation` | Command-line runners that measure model quality | Built |
| `connectors`, `connectors.gmail`, `connectors.calendar` | Shared Google calls (limits, retries, errors), reading email, listing events | Built |
| `mcp` | Offer the reads as tools; check and record every call | Built |
| `harness` | Simple lookups, the agent loop with its limits and plan, saved steps for continuing | Built |
| `workflows` | The daily brief and the urgent emails, in five fixed stages | Built |
| `watch` | Looks for new email by itself: urgent email in the chat at once, the rest once an hour | Built |
| `conversation` | Receive messages, keep conversations, continue interrupted runs | Built |
| `agent` | Email and Calendar Worker of a review; no request reaches them yet | Built |
| `orchestrator` | Runs both workers at the same time; the report is missing | Partly built |
| `grounding` | Check that claims have sources | Built |
| `common` | Shared types and error codes | Empty |

"Empty" means that the folder only has a `package-info.java`. What each package may not do is in the [architecture](03-architecture.md#module-boundaries).

### Endpoints

| Endpoint | Does |
|---|---|
| `GET /api/connection` | Shows the sign-in state and gives the CSRF token |
| `POST /api/session/sign-out` | Signs out of the app |
| `DELETE /api/connection` | Disconnects Google |
| `POST /api/runs` | Starts a run and returns its result |

Spring Security handles the Google sign-in addresses, so no controller has them.

### Database

| Table | Holds |
|---|---|
| `app_user`, `oauth_credential` | The user and the encrypted Google refresh token |
| `run`, `route_decision`, `span` | Each request, how it was routed, and its model calls |
| `spring_session`, `spring_session_attributes` | Browser sessions |

Planned tables are in the [data model](04-data-model.md).

## How to work here

1. Ask Jira what is next: `python .claude/skills/jira/jira.py next`. Never pick work from memory.
2. A ticket that changes application code needs a spec made with the `/speckit-*` commands first. The project owner runs `/speckit-clarify` between spec and plan. See the [Spec Kit workflow](spec-workflow.md).
3. Load the matching skill: `backend-dev`, `frontend-dev` or `testing`. For frontend work, also read [frontend/AGENTS.md](../frontend/AGENTS.md): this Next.js version differs from older ones.
4. Write tests for success and failure. Tests use fakes, never a real Google account or model.
5. Never read, print or edit `.env`. The repository is public, so use made-up data only.

Run the app with two terminals, both starting in the repository root:

```powershell
docker compose up -d
cd backend;  .\mvnw.cmd spring-boot:run
```

```powershell
cd frontend; npm install; npm run dev
```

Open http://localhost:3000. To test: `.\mvnw.cmd verify` in `backend/` (needs Docker), and `npm test`, `npm run lint` and `npm run build` in `frontend/` (Node 24). Setup and troubleshooting are in the [runbook](09-runbook.md).

## Where to read more

| Question | File |
|---|---|
| What must the product do? | [Requirements](02-requirements.md) |
| How do the parts fit together, including planned ones? | [Architecture](03-architecture.md) |
| Why was it decided this way? | [ADRs](adr/) |
| How does sign-in work, step by step? | [Authentication](Authentication.md) |
| How is access protected? | [Security](06-security.md) |
| How is quality measured? | [Test and evaluation plan](08-test-and-evaluation-plan.md), [evaluation](../evaluation/README.md) |
| What does each ticket mean? | [Backlog](backlog.md) |
| Which training topics must the demo show? | [L3a roadmap](roadmap/L3a-roadmap.md), the standard; [knowledge guide](roadmap/knowledge-guide.md) for slides |

## Keep this file right

Update it when a package goes from empty to built, or when the stack, an endpoint, a table or a top-level folder changes.
