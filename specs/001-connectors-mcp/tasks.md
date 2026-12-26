# Tasks: Google Connectors and Tool Access

**Input**: Design documents from `specs/001-connectors-mcp/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/)

**Tests**: Included, because SC-007 and constitution principle VI require them. All use synthetic data
and the fake Google server; no Google account is needed.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no unfinished dependency)
- **[Story]**: US1 = CDL-8, US2 = CDL-9, US3 = CDL-10, US4 = CDL-11
- "R1" to "R10" are the decisions in [research.md](research.md)

---

## Phase 1: Setup (CDL-8)

**Purpose**: Dependencies and settings

- [X] T001 Add the Security OAuth2 client and Session JDBC starters and their test starters to `backend/pom.xml`; exclude the `live` test group by default
- [X] T002 Add Google sign-in, session (7-day inactivity, 400-day cookie, `HttpOnly`, `SameSite=Lax`, no automatic schema creation) and `TOKEN_ENCRYPTION_KEY` settings to `backend/src/main/resources/application.properties`, per R1, R3 and R4
- [X] T003 [P] Add an empty `TOKEN_ENCRYPTION_KEY` with a comment on how to create it to `.env.example`

---

## Phase 2: Foundational (CDL-8, blocks all stories)

**Purpose**: Tables, encryption and the fake Google server

- [X] T004 Create the six tables and their constraints, including Spring Session's PostgreSQL script, in `backend/src/main/resources/db/migration/V2__connection_and_audit.sql`, per every table in data-model.md
- [X] T005 [P] Create the user entity and repository in `backend/src/main/java/com/claudeduet/persistence/AppUser.java` and `backend/src/main/java/com/claudeduet/persistence/AppUserRepository.java`, per data-model.md `app_user.id`, `app_user.google_subject`, `app_user.email`, `app_user.created_at`
- [X] T006 [P] Create the connection entity and repository in `backend/src/main/java/com/claudeduet/persistence/OAuthCredential.java` and `backend/src/main/java/com/claudeduet/persistence/OAuthCredentialRepository.java`, per data-model.md `oauth_credential.user_id`, `oauth_credential.singleton`, `oauth_credential.encrypted_refresh_token`, `oauth_credential.granted_scopes`, `oauth_credential.status`, `oauth_credential.connected_at`, `oauth_credential.updated_at`
- [X] T007 [P] Create the run entity and repository in `backend/src/main/java/com/claudeduet/persistence/Run.java` and `backend/src/main/java/com/claudeduet/persistence/RunRepository.java`, per data-model.md `run.id`, `run.user_id`, `run.request`, `run.status`, `run.stop_reason`, `run.prompt_version`, `run.model_id`, `run.tokens`, `run.cost`, `run.started_at`, `run.finished_at`
- [X] T008 [P] Create the audit entity and repository in `backend/src/main/java/com/claudeduet/persistence/Span.java` and `backend/src/main/java/com/claudeduet/persistence/SpanRepository.java`, per data-model.md `span.id`, `span.run_id`, `span.type`, `span.name`, `span.sanitized_args`, `span.decision`, `span.outcome`, `span.error_code`, `span.duration_ms`, `span.created_at`
- [X] T009 [P] Write encryption tests (round trip, different output each time, altered data rejected, missing or wrong-length key rejected) in `backend/src/test/java/com/claudeduet/security/TokenCipherTests.java`
- [X] T010 Implement AES-256-GCM token encryption that stops startup on a bad key in `backend/src/main/java/com/claudeduet/security/TokenCipher.java`, per R4
- [X] T011 [P] Create the fake Google server (sign-in keys, token and revoke endpoints, controllable failures) in `backend/src/test/java/com/claudeduet/support/FakeGoogle.java` and give tests dummy credentials in `backend/src/test/resources/application-test.properties`, per R10
- [X] T012 Write database tests (migration matches entities, second connection refused, deleting a run deletes its spans) in `backend/src/test/java/com/claudeduet/persistence/PersistenceTests.java`, and activate the test settings in `backend/src/test/java/com/claudeduet/BackendApplicationTests.java`

**Checkpoint**: `.\mvnw.cmd verify` passes without real Google values

---

## Phase 3: User Story 1 - Connect my Google account (Priority: P1, CDL-8) MVP

**Goal**: Sign in once, stay signed in for 7 days since last use, sign out and disconnect

**Independent Test**: Manual checks 1 to 6 in [quickstart.md](quickstart.md)

### Part A: Sign-in and encrypted storage

- [X] T013 [P] [US1] Write sign-in tests (success, declined, partial permissions, second account rejected and its access revoked, stored refresh token kept when none is returned, PKCE used, no token in the session, response or logs) in `backend/src/test/java/com/claudeduet/security/GoogleSignInTests.java`
- [X] T014 [P] [US1] Write access-token tests (cached until expiry, refreshed after restart, refused refresh sets `REAUTH_REQUIRED` with no retry, none returned after disconnect) in `backend/src/test/java/com/claudeduet/security/GoogleAccessTokensTests.java`
- [X] T015 [P] [US1] Create the small session principal (user ID and email only) in `backend/src/main/java/com/claudeduet/security/SessionUser.java`, per R2
- [X] T016 [P] [US1] Create the client for Google's token refresh and revoke endpoints, with R8 time limits, in `backend/src/main/java/com/claudeduet/security/GoogleTokenClient.java`
- [X] T017 [US1] Implement connection rules (save, one account only, granted scopes, status changes) in `backend/src/main/java/com/claudeduet/security/GoogleConnectionService.java`, per R5
- [X] T018 [US1] Implement in-memory access tokens with refresh in `backend/src/main/java/com/claudeduet/security/GoogleAccessTokens.java`
- [X] T019 [US1] Implement the sign-in success handler, which saves the connection and replaces the Google login object before the session is stored, and the failure redirects in `backend/src/main/java/com/claudeduet/security/GoogleSignInHandler.java`, per R2 and contracts/rest-api.md
- [X] T020 [US1] Configure offline access, conditional consent, no stored authorized client, protected `/api` paths, `401` responses and CSRF in `backend/src/main/java/com/claudeduet/security/SecurityConfig.java`, per R1 and R6

### Part B: Seven-day session and sign out

- [X] T021 [P] [US1] Write session tests (survives a restart, refused after 7 unused days, use extends it, sign out ends it at once and keeps the connection, missing CSRF token gives `403`) in `backend/src/test/java/com/claudeduet/security/BrowserSessionTests.java`
- [X] T022 [US1] Implement `GET /api/connection` and `POST /api/session/sign-out` in `backend/src/main/java/com/claudeduet/api/ConnectionController.java`, per contracts/rest-api.md

### Part C: Disconnect

- [X] T023 [P] [US1] Write disconnect tests (keys deleted, all sessions ended, Google asked to revoke, still deleted when Google is unreachable, runs kept, another account can connect) in `backend/src/test/java/com/claudeduet/api/DisconnectTests.java`
- [X] T024 [US1] Add disconnect (delete locally, end all sessions, then revoke) to `backend/src/main/java/com/claudeduet/security/GoogleConnectionService.java` and `DELETE /api/connection` to `backend/src/main/java/com/claudeduet/api/ConnectionController.java`, per R5

### Part D: Screen

- [X] T025 [P] [US1] Add server-only calls that forward the session cookie and CSRF token to `frontend/lib/api.ts`, per R6
- [X] T026 [US1] Add sign-out and disconnect server actions in `frontend/app/actions.ts`
- [X] T027 [US1] Show sign-in, email, Gmail and Calendar access, sign-in errors, sign out and disconnect in `frontend/components/ConnectionCard.tsx`, and place it in `frontend/app/page.tsx`
- [X] T028 [US1] Update `docs/04-data-model.md`, `docs/05-api-spec.md`, `docs/06-security.md` and `docs/09-runbook.md` for sign-in, sessions and the new key
- [X] T029 [US1] Run the automated checks and manual checks 1 to 6 from `specs/001-connectors-mcp/quickstart.md`; record results in `docs/08-test-and-evaluation-plan.md` and the CDL-8 status in `docs/backlog.md` (check 4 deferred by the owner; covered by automated tests)

**Checkpoint**: CDL-8 is done. Stop here on Day 2.

---

## Phase 4: User Story 2 - Read recent email as evidence (Priority: P2, CDL-9)

**Goal**: Search mail and open one message as bounded evidence records

**Independent Test**: Gmail tests pass against the fake server; one live read succeeds

- [X] T030 [US2] Add the Google Gmail and Calendar clients (versions in R7) to `backend/pom.xml`
- [X] T031 [P] [US2] Create the evidence record and result types, including the 500-character excerpt cut, in `backend/src/main/java/com/claudeduet/connectors/EvidenceRecord.java` and `backend/src/main/java/com/claudeduet/connectors/ReadResult.java`, per data-model.md "In memory only" and contracts/mcp-tools.md
- [X] T032 [P] [US2] Create the connector error with codes from contracts/mcp-tools.md in `backend/src/main/java/com/claudeduet/connectors/ConnectorException.java`
- [X] T033 [P] [US2] Write retry tests (timeout, `429`, `5xx`, `Retry-After`, 30 s limit, rate-limit `403` retried, permission `401`/`403` not retried) in `backend/src/test/java/com/claudeduet/connectors/GoogleCallsTests.java`
- [X] T034 [US2] Implement the shared Google caller (time limits, at most 2 retries, scope check, connection rechecked before returning a result) in `backend/src/main/java/com/claudeduet/connectors/GoogleCalls.java`, per R8 and FR-021
- [X] T035 [P] [US2] Add Gmail list and get responses with synthetic messages to `backend/src/test/java/com/claudeduet/support/FakeGoogle.java`
- [X] T036 [P] [US2] Write search text tests (each field, combined, quotes and operators as plain text, epoch-second dates, default range) in `backend/src/test/java/com/claudeduet/connectors/gmail/GmailQueryTests.java`
- [X] T037 [P] [US2] Write connector tests (cap, empty result, missing fields, long and HTML-only bodies, attachment only, Spam and Trash refused, disconnect during a read, instructions in text returned as data, no content in logs) in `backend/src/test/java/com/claudeduet/connectors/gmail/GmailConnectorTests.java`
- [X] T038 [US2] Implement the search text builder in `backend/src/main/java/com/claudeduet/connectors/gmail/GmailQuery.java`, per R7 and FR-022
- [X] T039 [US2] Implement search and get in `backend/src/main/java/com/claudeduet/connectors/gmail/GmailConnector.java`, per R7 and FR-023
- [X] T040 [US2] Add the opt-in live Gmail read, using the local database and printing counts only, in `backend/src/test/java/com/claudeduet/live/LiveGmailTests.java`; run it with the command in `specs/001-connectors-mcp/quickstart.md`
- [X] T041 [US2] Tick the CDL-9 criteria in `docs/backlog.md` and update the ticket in Jira

**Checkpoint**: Email reads work on their own

---

## Phase 5: User Story 3 - Review upcoming meetings (Priority: P3, CDL-10)

**Goal**: List calendar events with only the values Google returns

**Independent Test**: Calendar tests pass against the fake server; one live read succeeds

- [X] T042 [P] [US3] Add Calendar event responses with synthetic events to `backend/src/test/java/com/claudeduet/support/FakeGoogle.java`
- [X] T043 [P] [US3] Write connector tests (all-day, recurring, cancelled, other time zone, missing title or attendees, more than 20 attendees, empty range, cap, calendar permission missing while Gmail works) in `backend/src/test/java/com/claudeduet/connectors/calendar/CalendarConnectorTests.java`
- [X] T044 [US3] Implement event listing in `backend/src/main/java/com/claudeduet/connectors/calendar/CalendarConnector.java`, per R7 and contracts/mcp-tools.md
- [X] T045 [US3] Add the opt-in live Calendar read, using the local database and printing counts only, in `backend/src/test/java/com/claudeduet/live/LiveCalendarTests.java`; run it
- [X] T046 [US3] Tick the CDL-10 criteria in `docs/backlog.md` and update the ticket in Jira

**Checkpoint**: Both sources work independently

---

## Phase 6: User Story 4 - Controlled tool interface (Priority: P4, CDL-11)

**Goal**: Every read goes through one validated, authorized and audited MCP path

**Independent Test**: List the tools, call each with valid and invalid arguments, save the exchange

- [X] T047 [US4] Add the MCP Java SDK 2.2.1 to `backend/pom.xml`
- [X] T048 [P] [US4] Write executor tests (invalid arguments and unknown tools never reach Google, authorization, no second retry, one sanitized span per call, including refused calls) in `backend/src/test/java/com/claudeduet/mcp/ToolExecutorTests.java`
- [X] T049 [P] [US4] Write protocol tests (exactly the expected tools, three for now, schemas, each error code, no send or delete tool, caller without the secret gets `401`) in `backend/src/test/java/com/claudeduet/mcp/McpProtocolTests.java`; CDL-24, 29, 30 and 37 each add their tool to the expected list
- [X] T050 [P] [US4] Define the three tools, their schemas and untrusted-data notes in `backend/src/main/java/com/claudeduet/mcp/ToolDefinitions.java`, per contracts/mcp-tools.md
- [X] T051 [P] [US4] Implement the audit writer in `backend/src/main/java/com/claudeduet/observability/AuditTrail.java`, per data-model.md `span.sanitized_args`
- [X] T052 [US4] Implement the tool handlers and MCP server at `/mcp`, with the start-up secret, in `backend/src/main/java/com/claudeduet/mcp/McpServerConfig.java`, and allow that path in `backend/src/main/java/com/claudeduet/security/SecurityConfig.java`, per R9
- [X] T053 [US4] Implement the MCP client in `backend/src/main/java/com/claudeduet/mcp/McpToolClient.java`, per R9
- [X] T054 [US4] Implement the single entry point (validate, authorize, call, audit) in `backend/src/main/java/com/claudeduet/mcp/ToolExecutor.java`
- [X] T055 [US4] Save a sample exchange with synthetic data in `docs/evidence/mcp-trace.json`
- [X] T056 [US4] Record the MCP transport decision in `docs/adr/0007-mcp-inside-the-backend.md` and the search fields in `docs/05-api-spec.md`
- [X] T061 [US4] Explain MCP roles, transports and primitives on one page in `docs/mcp.md` (G3.2)
- [X] T057 [US4] Last, after T058 to T061: tick the CDL-11 criteria in `docs/backlog.md` and update the ticket in Jira

**Checkpoint**: All four tickets work through one path

---

## Phase 7: Polish and cross-cutting checks

- [X] T058 [P] Write a test that no send, delete or calendar-write call exists in the backend code (FR-012) in `backend/src/test/java/com/claudeduet/security/ReadOnlyTests.java` (CDL-29 must narrow this test to allow only event creation after approval)
- [X] T059 Search logs, the database and saved files for credentials and real content (SC-003), and record the result in `docs/08-test-and-evaluation-plan.md`
- [X] T060 Run all of `specs/001-connectors-mcp/quickstart.md` once more and fix any step that is out of date (check 4 skipped by the owner; covered by automated tests)

---

## Dependencies & Execution Order

```text
Setup → Foundational → US1 (CDL-8) → US2 (CDL-9) → US3 (CDL-10) → US4 (CDL-11) → Polish
```

- **US1** needs only the foundation.
- **US2** needs US1's access tokens (T018).
- **US3** needs the shared evidence and caller from US2 (T031 to T034), not Gmail itself.
- **US4** needs US2 and US3.
- Inside a story, write the tests first and see them fail, then build in the listed order.

## Parallel Examples

- **Foundational**: T005 to T008, and the fake server T011
- **US1**: tests T013 and T014; T015 and T016
- **US2**: T031 and T032; tests T036 and T037
- **US3**: T042 and T043
- **US4**: T048, T049, T050 and T051

## Implementation Strategy

1. **23/12, MVP, done**: Phases 1 to 3 (T001 to T029).
2. **28/12–29/12**: CDL-9, CDL-10, then CDL-11, each checked before the next. CDL-12, 13, 14 and 20 come
   first; dates are in `docs/backlog.md`.
3. Only the last US1 task and the live reads need your Google setup.
4. T061 was added on 2026-12-24, so its number is out of order. T057 closes CDL-11, so do it last, after
   T058 to T061.
