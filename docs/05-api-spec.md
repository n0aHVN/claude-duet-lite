# API Specification

Status: the table says what is built.
Details: [REST contract](../specs/001-connectors-mcp/contracts/rest-api.md).

## REST
| Method and path | Purpose | Status |
|---|---|---|
| `GET /actuator/health` | Health | Built |
| `GET /oauth2/authorization/google` | Sign in | Built |
| `GET /api/connection` | Session and Google access state | Built |
| `POST /api/session/sign-out` | End this browser session | Built |
| `DELETE /api/connection` | Disconnect Google, end all sessions | Built |
| `POST /api/runs` `{ "request": "...", "conversationId": null }` | Send a message ([contract](../specs/003-harness-agent/contracts/rest-api.md)). An empty `conversationId` starts a new conversation; the answer holds its ID. `route` is null when the model failed before a path was chosen | Built. `sources` lists the sources of the reply, which does not repeat them. `workers` lists the helpers of a review with status, items read, findings and seconds ([contract](../specs/006-multi-agent/contracts/rest-api.md)); empty for other paths |
| `GET /api/conversations/latest` | Messages of the latest conversation, for the chat page after a reload; 204 when there is none | Built |
| `GET /api/runs` | Run history | Planned (CDL-26) |
| `GET /api/runs/{id}` | Result, route, trace | Planned (CDL-16) |
| `GET /api/runs/{id}/evidence/{position}` | One source of an answer with exactly the passages that support it ([contract](../specs/004-daily-brief-skills/contracts/open-source.md)) | Built |
| `POST /api/approvals/{id}/approve` or `/deny` | Decide about a card; `approve` takes the text on the screen, for a new email also the subject, for events the ticked ones with their values; sends or creates once and answers with the result ([contract](../specs/005-approval-send-reply/contracts/rest-api.md)) | Built (CDL-55, CDL-56, CDL-29) |
| `POST /api/approvals/{id}/check` | Overlaps of events after the user changed a time on the card; saves and changes nothing | Built (CDL-29) |
| `POST /api/runs/{id}/resume` | Continue an interrupted run ([contract](../specs/003-harness-agent/contracts/rest-api.md)); 404 `RUN_NOT_FOUND`, 409 `RUN_ACTIVE` | Built |
| `POST /api/runs/{id}/feedback` | Rate a result | Planned (CDL-35) |
| `GET /api/costs` | Cost per run and per day | Planned (CDL-35) |
| `GET /api/memory`, `PUT` or `DELETE /api/memory/{id}` | View, edit, delete remembered senders | Planned (CDL-37) |
| `GET /api/messages` | Messages that the app started and no page has shown yet, oldest first, at most 50 | Built (CDL-47) |
| `POST /api/messages/{runId}/read` | Mark a message as read; 404 when the user has no such message | Built (CDL-47) |
| `GET` or `POST /api/documents`, `DELETE /api/documents/{id}` | List, upload, delete documents | Idea (CDL-39) |

## MCP tools
| Tool | Input | Permission |
|---|---|---|
| `gmail_search_messages` | keywords, sender, mailbox (`received`, `sent` or `all`; default `received`), from, to, unread_only, max_results | ALLOW |
| `gmail_get_message` | message_id | ALLOW |
| `calendar_list_events` | from, to, max_results | ALLOW |
| `gmail_send_reply` | email to answer, thread, recipient, subject, text, approval; all filled in by code from the approved card | ASK, only for the approval step |
| `gmail_find_sent` | approval, since | ALLOW, only for the approval step |
| `gmail_send_new` | recipient, subject, text, approval; all filled in by code from the approved card, the recipient is an address that the user typed | ASK, only for the approval step |
| `calendar_create_event` | title, start, end, time zone, location, description and an ID; all filled in by code from the approved card, no field for guests | ASK, only for the approval step |
| `calendar_find_event` | ID of an event; answers with its times, its version, and whether it has guests or repeats | ALLOW, only for the approval step |
| `calendar_search_events` (CDL-57) | words, from, to, max_results | ALLOW, only for the approval step |
| `calendar_move_event` (CDL-57) | event, its version, new start, new end, time zone, approval; all filled in by code from the approved card | ASK, only for the approval step |
| `docs_search` (idea, CDL-30) | query, max_results | ALLOW |
| `memory_save_sender` (CDL-37) | sender, note | ASK |
| `day_review_list` (idea, CDL-48) | from, to | ALLOW |

The first three are built (CDL-11), see [MCP in this project](mcp.md) and the [contract](../specs/001-connectors-mcp/contracts/mcp-tools.md). `gmail_send_reply`, `gmail_send_new`, `gmail_find_sent`, `calendar_create_event`, `calendar_find_event`, `calendar_search_events` and `calendar_move_event` are built (CDL-55, CDL-56, CDL-29 and CDL-57, [contract](../specs/005-approval-send-reply/contracts/tools.md)); no model sees them. The others are planned. `gmail_search_messages` takes separate fields and not Gmail's search language, so an operator typed into a field is plain text. All arguments of the two list tools are optional. No tool deletes email or events. The only calendar writes are creating an approved event (CDL-29) and moving one (CDL-57), both built.
Writes carry an idempotency key of run and step.

## Run statuses
`COMPLETED`, `PARTIAL`, `WAITING_APPROVAL`, `FAILED`, `LIMIT_REACHED`.

`POST /api/runs` explains the end of a run in `stopReason`. When the model gives no answer:

| `status` | `stopReason` | Meaning |
|---|---|---|
| `FAILED` | `MODEL_FAILED` | Every allowed try failed, the failure is not temporary, or the model is paused; `reply` says which |
| `LIMIT_REACHED` | `OUT_OF_TIME` | The next model call might not end within the time of the run, so it was not started |

A simple lookup (`DIRECT_TOOL`) ends in one of these ways:

| `status` | `stopReason` | Meaning |
|---|---|---|
| `COMPLETED` | `ANSWERED` | `reply` holds the answer, `sources` its sources |
| `COMPLETED` | `NOT_FOUND` | Nothing matched, or nothing that was read answers the question; `reply` names the period |
| `FAILED` | `RETRIEVAL_FAILED` | The source could not be read, or its permission is missing |
| `FAILED` | `INSUFFICIENT_EVIDENCE` | Two answers in a row had no valid source; none is shown |
| `FAILED` | `INVALID_ARGUMENTS` | The model proposed wrong search values twice; nothing was read |

The agent (`SINGLE_AGENT`) uses the first four of these, and:

| `status` | `stopReason` | Meaning |
|---|---|---|
| `COMPLETED` | `HANDED_OVER` | `reply` is a question; the next message can answer it |
| `PARTIAL` | `SOURCE_MISSING` | A source could not be read, or only a part of the answer was found |
| `PARTIAL` | `SOURCE_CUT` | Nothing was found, but a long email was read only in part |
| `LIMIT_REACHED` | `STEP_LIMIT`, `TOKEN_LIMIT`, `COST_LIMIT`, `OUT_OF_TIME` | Stopped at a limit; `reply` holds what was found so far |
| `LIMIT_REACHED` | `NO_PROGRESS` | It repeated the same reads without anything new |
| `FAILED` | `NO_DECISION` | The model neither read anything nor could say why |

A reply (workflow `email-reply`) ends in one of these ways:

| `status` | `stopReason` | Meaning |
|---|---|---|
| `WAITING_APPROVAL` | `APPROVAL_REQUIRED` | `card` holds the reply; nothing was sent |
| `COMPLETED` | `HANDED_OVER` | `reply` asks which email is meant or what to say |
| `COMPLETED` | `USE_CARD` | The user agreed in the chat; only the button on the card sends |
| `COMPLETED` | `EMAIL_NOT_POSSIBLE` | Own email, no usable sender, or a wish such as a copy or a later time |
| `FAILED` | `SENDING_NOT_ALLOWED` | Google has not granted the permission to send; nothing was read |

After the decision about the card the same run ends as `COMPLETED` with `EMAIL_SENT`, `APPROVAL_DENIED`, `APPROVAL_EXPIRED`, `APPROVAL_REPLACED` or `APPROVAL_CANCELLED`, as `FAILED` with `EMAIL_NOT_SENT`, or as `PARTIAL` with `EMAIL_UNKNOWN`.

Every path can also end as:

| `status` | `stopReason` | Meaning |
|---|---|---|
| `FAILED` | `INTERRUPTED` | The app stopped, and nobody continued the run within 23 hours, or Google was disconnected |
| `FAILED` | `CANNOT_CONTINUE` | The app was updated, so the saved steps do not fit any more |

The daily brief (`WORKFLOW`) ends as `COMPLETED` / `ANSWERED`, or `NOT_FOUND` on an empty day, and:

| `status` | `stopReason` | Meaning |
|---|---|---|
| `PARTIAL` | `SOURCE_MISSING` | Gmail or Google Calendar could not be read; `reply` names it |
| `FAILED` | `STAGE_FAILED` | One stage gave no valid result; `reply` names only the stage |
| `FAILED` | `RETRIEVAL_FAILED` | Neither source could be read |
| `LIMIT_REACHED` | `TOKEN_LIMIT`, `COST_LIMIT`, `OUT_OF_TIME` | Stopped at a limit; there is no brief |

A review by two workers (`MULTI_AGENT`) ends as `COMPLETED` / `ANSWERED` or `NOT_FOUND`, and:

| `status` | `stopReason` | Meaning |
|---|---|---|
| `PARTIAL` | `WORKER_FAILED` | One helper failed; `reply` shows what the other one found |
| `FAILED` | `WORKER_FAILED` | Both helpers failed |
| `PARTIAL` | `WORKER_LIMIT` | A helper stopped at a limit; its findings so far are shown |
| `PARTIAL` | `NOT_COMPARED` | Both helpers finished, but their findings could not be compared |
| `FAILED` | `STAGE_FAILED` | Topic and days could not be read from the request |

## Evidence outcomes
`UNKNOWN`, `NOT_FOUND`, `INSUFFICIENT_EVIDENCE`, `RETRIEVAL_FAILED`.

## Error codes
`INVALID_TOOL`, `INVALID_ARGUMENTS`, `PERMISSION_DENIED`, `APPROVAL_REQUIRED`, `APPROVAL_EXPIRED`, `CONNECTOR_UNAVAILABLE`, `TOO_MANY_READS`, `NO_SPACE`, `OUT_OF_TIME`, `WORKER_FAILED`.

Why a run ended is in `stopReason`; the values of the agent are in the [contract](../specs/003-harness-agent/contracts/rest-api.md).
