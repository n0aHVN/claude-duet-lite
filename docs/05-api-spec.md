# API Specification

Status: health, sign-in and connection endpoints are built; everything else is planned.
Details: [REST contract](../specs/001-connectors-mcp/contracts/rest-api.md).

## REST
| Method and path | Purpose | Status |
|---|---|---|
| `GET /actuator/health` | Health | Built |
| `GET /oauth2/authorization/google` | Sign in | Built |
| `GET /api/connection` | Session and Google access state | Built |
| `POST /api/session/sign-out` | End this browser session | Built |
| `DELETE /api/connection` | Disconnect Google, end all sessions | Built |
| `POST /api/runs` `{ "request": "..." }` | Start a run | Planned (CDL-14) |
| `GET /api/runs` | Run history | Planned (CDL-26) |
| `GET /api/runs/{id}` | Result, route, trace | Planned (CDL-16) |
| `GET /api/runs/{id}/evidence/{sourceId}` | Source excerpt | Planned (CDL-18) |
| `POST /api/approvals/{id}/approve` or `/deny` | Decide an action | Planned (CDL-24) |

## MCP tools
| Tool | Input | Permission |
|---|---|---|
| `gmail_search_messages` | query, window, max_results | ALLOW |
| `gmail_get_message` | message_id | ALLOW |
| `calendar_list_events` | from, to, max_results | ALLOW |
| `gmail_create_draft` | to, subject, body | ASK |
| `calendar_create_event` (CDL-29) | title, start, end, time zone, location, description | ASK |

No send, delete or calendar-write tool is registered.

## Run statuses
`COMPLETED`, `PARTIAL`, `WAITING_APPROVAL`, `FAILED`, `LIMIT_REACHED`.

## Evidence outcomes
`UNKNOWN`, `NOT_FOUND`, `INSUFFICIENT_EVIDENCE`, `RETRIEVAL_FAILED`.

## Error codes
`INVALID_TOOL`, `INVALID_ARGUMENTS`, `PERMISSION_DENIED`, `APPROVAL_REQUIRED`, `APPROVAL_EXPIRED`, `INJECTION_ATTEMPT`, `FABRICATED_FACT`, `INVALID_CITATION`, `NO_PROGRESS_LOOP`, `BUDGET_EXHAUSTED`, `CONNECTOR_UNAVAILABLE`, `WORKER_FAILED`, `PREMATURE_COMPLETION`.
