# API Specification

Status: health, sign-in, connection and run-start endpoints are built; everything else is planned.
Details: [REST contract](../specs/001-connectors-mcp/contracts/rest-api.md).

## REST
| Method and path | Purpose | Status |
|---|---|---|
| `GET /actuator/health` | Health | Built |
| `GET /oauth2/authorization/google` | Sign in | Built |
| `GET /api/connection` | Session and Google access state | Built |
| `POST /api/session/sign-out` | End this browser session | Built |
| `DELETE /api/connection` | Disconnect Google, end all sessions | Built |
| `POST /api/runs` `{ "request": "...", "previousRunId": null }` | Start a run, or answer a question from an earlier one ([contract](../specs/002-prompts-routing/contracts/rest-api.md)). `route` is null when the model failed before a path was chosen | Built; workflow, agent and tool paths answer `PATTERN_NOT_AVAILABLE` until CDL-15 and CDL-16 |
| `GET /api/runs` | Run history | Planned (CDL-26) |
| `GET /api/runs/{id}` | Result, route, trace | Planned (CDL-16) |
| `GET /api/runs/{id}/evidence/{sourceId}` | Source excerpt | Planned (CDL-18) |
| `POST /api/approvals/{id}/approve` or `/deny` | Decide an action | Planned (CDL-24, CDL-29) |
| `POST /api/runs/{id}/resume` | Continue a stopped run | Planned (CDL-31) |
| `POST /api/runs/{id}/feedback` | Rate a result | Planned (CDL-35) |
| `GET /api/costs` | Cost per run and per day | Planned (CDL-35) |
| `GET /api/memory`, `PUT` or `DELETE /api/memory/{id}` | View, edit, delete remembered senders | Planned (CDL-37) |
| `GET` or `POST /api/documents`, `DELETE /api/documents/{id}` | List, upload, delete documents | Planned (CDL-39) |

## MCP tools
| Tool | Input | Permission |
|---|---|---|
| `gmail_search_messages` | keywords, sender, from, to, unread_only, max_results | ALLOW |
| `gmail_get_message` | message_id | ALLOW |
| `calendar_list_events` | from, to, max_results | ALLOW |
| `gmail_create_draft` | to, subject, body | ASK |
| `calendar_create_event` (CDL-29) | title, start, end, time zone, location, description | ASK |
| `docs_search` (CDL-30) | query, max_results | ALLOW |
| `memory_save_sender` (CDL-37) | sender, note | ASK |

All tools are planned. No tool sends or deletes email, or changes or deletes events. The only calendar write is creating an approved event.
Writes carry an idempotency key of run and step.

## Run statuses
`COMPLETED`, `PARTIAL`, `WAITING_APPROVAL`, `FAILED`, `LIMIT_REACHED`.

## Evidence outcomes
`UNKNOWN`, `NOT_FOUND`, `INSUFFICIENT_EVIDENCE`, `RETRIEVAL_FAILED`.

## Error codes
`INVALID_TOOL`, `INVALID_ARGUMENTS`, `PERMISSION_DENIED`, `APPROVAL_REQUIRED`, `APPROVAL_EXPIRED`, `INJECTION_ATTEMPT`, `FABRICATED_FACT`, `INVALID_CITATION`, `NO_PROGRESS_LOOP`, `BUDGET_EXHAUSTED`, `CONNECTOR_UNAVAILABLE`, `WORKER_FAILED`, `PREMATURE_COMPLETION`.
