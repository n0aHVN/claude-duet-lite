---
name: backend-dev
description: Backend development for Claude Duet Lite (Java 21, Spring Boot 4, JPA, Flyway). Use when adding or changing anything under backend/ - APIs, persistence, connectors, routing, harness, security.
---

# Backend development

## Before writing code
- Package boundaries and routing: `docs/03-architecture.md` and each `package-info.java`.
- Entities: `docs/04-data-model.md`. API: `docs/05-api-spec.md`. Permissions: `docs/06-security.md`.
- This is Spring Boot 4: check artifact and class names against the current version,
  since many examples online are for Boot 3.

## Conventions
- Base package `com.claudeduet`; put code in the package that owns the responsibility.
- Constructor injection; records for request, response and model-output types.
- Validate requests and model output (Jakarta Validation) before using them.
- Schema changes only through a new Flyway migration in `src/main/resources/db/migration`.
  Never edit an applied migration; `ddl-auto` stays `validate`.
- Authorization is checked in code on every tool call, never left to a prompt.
- Runs have bounded turns, time, tokens and cost, and end in an explicit status.
- No tokens, keys or email/calendar content in logs, traces or error messages.
- External access goes through MCP tools; no email deletion. The only email writes are sending an approved reply to the sender of an email (CDL-55) and an approved new email to an address that the user typed (CDL-56). The only calendar writes are creating an event (CDL-29) and moving an own event without guests (CDL-57), both after approval; never delete events or change them in another way.

## Verify (PowerShell, from `backend/`)
Docker Desktop must be running (Testcontainers).

```powershell
.\mvnw.cmd verify
```

To run the app: `docker compose up -d` in the repo root, then `.\mvnw.cmd spring-boot:run`.
Tests: use the `testing` skill.
