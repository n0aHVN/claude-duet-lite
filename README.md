# Claude Duet Lite

A bounded personal-work assistant for Gmail and Google Calendar that routes each request to a Workflow, a Single Agent or Multi-agent execution under one policy-enforcing harness.

**Status:** Day 1 of 20. Project skeleton and documents only; no product features yet.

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

Also: [backlog](docs/backlog.md) · [Spec Kit workflow](docs/spec-workflow.md) · [ADRs](docs/adr/) · [project brief](docs/project-brief.md) · [Day 1 notes](docs/day-01-setup.md)
