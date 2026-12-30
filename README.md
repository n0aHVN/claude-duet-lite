# Claude Duet Lite

A bounded personal-work assistant for Gmail and Google Calendar that routes each request to a Workflow, a Single Agent or Multi-agent execution under one policy-enforcing harness.

**Status (30/12/2026):** Google sign-in, checked model calls, request routing, simple questions about Gmail and Calendar in the chat, follow-up questions, an agent for questions that need several reads, the daily brief, urgent emails, opening the source of an answer, continuing an interrupted question, a review of emails and calendar by two workers, replies and new emails that are sent once after approval, calendar events from emails that are created once after approval, two Skills and an [evaluation set](evaluation/README.md) work. Moving an event is not built yet. Demo planned for 15/01/2027.

## Problem
Planning a day means reading Gmail and Google Calendar by hand. Important messages get missed, meetings mentioned in emails may never reach the calendar, and assistants that summarize can invent facts or act without consent.

**For:** one person who organizes their work through Gmail and Google Calendar.

| Input | AI does | Output |
|---|---|---|
| Recent emails, upcoming events | Recommends how to handle the request, ranks, summarizes, finds meetings and conflicts | A daily brief with sources, and replies or events that wait for approval |

**Success measures:** at least 90% of model outputs match their schema, every factual claim has a source, and nothing is written to Google without approval. Results will be reported from the evaluation set.

## Quick start
```powershell
docker compose up -d
cd backend;  .\mvnw.cmd spring-boot:run      # terminal 1
cd frontend; npm install; npm run dev        # terminal 2, Node 20.9+
```
Open http://localhost:3000. Details: [runbook](docs/09-runbook.md).

## Layout
| Path | Content |
|---|---|
| `backend/` | Java 21, Spring Boot 4 |
| `frontend/` | Next.js, TypeScript, Tailwind |
| `docs/` | Documents below |

## Documents
1. [Product requirements](docs/01-product-requirements.md)
2. [Requirements](docs/02-requirements.md)
3. [Architecture](docs/03-architecture.md)
4. [Data model](docs/04-data-model.md)
5. [API specification](docs/05-api-spec.md)
6. [Security](docs/06-security.md)
7. [UI design](docs/07-ui-design.md)
8. [Test and evaluation plan](docs/08-test-and-evaluation-plan.md)
9. [Runbook](docs/09-runbook.md)
10. [Release and demo](docs/10-release-and-demo.md)

Also: [project summary](docs/project-summary.md) · [backlog](docs/backlog.md) · [L3a roadmap](docs/roadmap/L3a-roadmap.md) · [knowledge guide](docs/roadmap/knowledge-guide.md) · [Spec Kit workflow](docs/spec-workflow.md) · [ADRs](docs/adr/) · [project brief](docs/project-brief.md)
