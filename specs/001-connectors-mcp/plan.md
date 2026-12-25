# Implementation Plan: Google Connectors and Tool Access

**Branch**: `001-connectors-mcp` (spec name; work is on `main`) | **Date**: 2026-12-23 | **Spec**: [spec.md](./spec.md)

## Summary

Connect one Google account, keep its refresh token encrypted, and read Gmail and Calendar as bounded
evidence records through three MCP tools. Spring Security handles sign-in, Spring Session keeps the
browser signed in, and one tool executor validates, authorizes and audits every call.

## Technical Context

**Language/Version**: Java 21; TypeScript on Node 24

**Primary Dependencies**: Spring Boot 4.2.1 (existing). New: Security OAuth2 client, Session JDBC,
Google Gmail and Calendar clients, MCP Java SDK 2.2.1. Next.js 16 (existing), nothing new.

**Storage**: PostgreSQL 16, Flyway `V2`

**Testing**: JUnit, Testcontainers, a fake Google server; live reads opt-in

**Target Platform**: local Windows PC, loopback only

**Project Type**: web application

**Performance Goals**: a default read in under 5 s; hard stop at 30 s per tool call

**Constraints**: read-only scopes; no credentials in logs, traces, sessions or responses; public
repository

**Scale/Scope**: one user, one Google account, at most 20 results per call

## Constitution Check

Checked before research and again after design: **pass, no exceptions**.

| Principle | How the design meets it |
|---|---|
| I. Simplest pattern | Plain code only; no model or agent in this feature |
| II. Backend decides | The executor authorizes each call; only three tools are registered |
| III. Determinism | Schema checks before Google; caps, 30 s limit, 2 retries, none for authorization |
| IV. Evidence | Source IDs on every record; missing fields listed, never guessed |
| V. Defence in depth | Read-only scopes, server checks, encryption, CSRF, audit; content is untrusted |
| VI. Evaluation | Success and failure tests for each story; synthetic data only |
| Non-negotiables | No send, delete or calendar-write code; tokens never logged or committed |

## Project Structure

### Documentation (this feature)

```text
specs/001-connectors-mcp/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── contracts/rest-api.md, contracts/mcp-tools.md
└── tasks.md            # created by /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/main/java/com/claudeduet/
├── security/              # sign-in, session principal, token encryption, access tokens, disconnect
├── api/                   # connection and sign-out endpoints
├── persistence/           # app_user, oauth_credential, run, span
├── connectors/            # shared evidence record, errors, retry
│   ├── gmail/             # search and get
│   └── calendar/          # list events
└── mcp/                   # server, client, tool definitions, executor
backend/src/main/resources/db/migration/V2__connection_and_audit.sql
backend/src/test/java/com/claudeduet/   # same packages, plus the fake Google server
frontend/
├── app/page.tsx, app/actions.ts        # sign out, disconnect
├── components/ConnectionCard.tsx
└── lib/api.ts
```

**Structure Decision**: the existing backend and frontend, using the packages created on Day 1.

## Delivery order

| Ticket | Delivers | Dates |
|---|---|---|
| CDL-8 | `V2`, sign-in, encryption, session, sign out, disconnect, connection card | 23/12, done |
| CDL-9 | Evidence record, retry, Gmail search and get | 28/12 |
| CDL-10 | Calendar listing | 28/12–29/12 |
| CDL-11 | MCP server and client, executor, audit, saved sample exchange, one page on MCP | 29/12 |

Spec 002 (CDL-12, CDL-14) is built between CDL-8 and CDL-9, as planned in `docs/backlog.md`.

## Risks

- After CDL-8 the backend does not start without the Google values and the encryption key.
- MCP SDK 2.x is recent; many examples are for 1.x.
- Existing docs need updating with the code: `04-data-model.md`, `05-api-spec.md` (search takes fields,
  not `query`), `06-security.md`, `09-runbook.md`, and an ADR for the MCP transport.

## Complexity Tracking

None.
