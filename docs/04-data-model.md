# Data Model

Status: `app_user`, `oauth_credential`, `run`, `span` and the session tables are built (CDL-8, migration `V2`), and so are `route_decision` (CDL-14, `V3`), `conversation` and `evidence` (CDL-52, `V4`). `V5` adds `ASK` to `span.decision` (CDL-17). The rest is planned.
Field rules: [connectors](../specs/001-connectors-mcp/data-model.md), [prompts and routing](../specs/002-prompts-routing/data-model.md).

```mermaid
erDiagram
  APP_USER ||--o| OAUTH_CREDENTIAL : has
  APP_USER ||--o{ CONVERSATION : has
  CONVERSATION ||--o{ RUN : contains
  APP_USER ||--o{ RUN : starts
  RUN ||--o| ROUTE_DECISION : records
  RUN ||--o{ SPAN : traces
  RUN ||--o{ EVIDENCE : collects
  RUN ||--o{ APPROVAL : requests
  RUN ||--o{ RUN_STEP : saves
  RUN ||--o{ FEEDBACK : receives
  APP_USER ||--o{ USER_MEMORY : keeps
  APP_USER ||--o| EMAIL_WATCH : has
  APP_USER ||--o{ EMAIL_TRIAGE : has
  RUN |o--o{ EMAIL_TRIAGE : reports
  RUN ||--o{ DAY_REVIEW_ITEM : asks
  APP_USER |o--o{ DOCUMENT : uploads
  DOCUMENT ||--o{ DOCUMENT_CHUNK : contains
```

| Table | Key fields |
|---|---|
| `app_user` | id, google_subject, email |
| `oauth_credential` | user_id, singleton, encrypted_refresh_token, granted_scopes, status, timestamps; at most one row |
| `spring_session`, `spring_session_attributes` | Browser sessions: user ID and email, no Google tokens |
| `conversation` | id, user_id, created_at, last_message_at |
| `run`: one message and its reply | id, user_id, conversation_id, request, previous_run_id, status, stop_reason, reply, tokens, cost, timestamps |
| `route_decision` | run_id, recommended_pattern, selected_pattern, workflow, reason, confidence |
| `span` | run_id, type, name, sanitized_args, decision (`ALLOW`, `ASK` or `DENY`, only for tool calls), duration_ms, error_code |
| `evidence` | run_id, position, source_id, source_type, provider_id, retrieved_at, and sender, subject and time of an email or title, start and end of an event; never the text. CDL-18 decides how an excerpt is shown |
| `approval` | run_id, user_id, action_fingerprint, status, expires_at |
| `span`, type `TOOL` | one tool call, also a refused one: dates, limits and flags; only the length of search words, senders and message IDs |
| `span`, type `MODEL_CALL` | prompt name, version and hash, model, tokens and cost of one model call; effort is planned (CDL-34) |
| `run_step` (CDL-31) | run_id, step, status, saved_result; unique on run_id + step, used as the idempotency key. Holds what the model wrote, and only the values and IDs of a read, never email or event content; deleted when the run ends, at the latest after 24 hours or at the next start. The record of a step that changed something stays, with its key and the ID of what was made |
| `user_memory` (CDL-37) | user_id, sender, note, source, updated_at; unique on user_id + sender |
| `run`, new fields (CDL-47) | schedule_key (unique per user, empty for a request of the user), read_at; `request` may be empty only with a schedule_key |
| `email_watch` (CDL-47) | user_id, enabled, checked_until, last_error_code |
| `email_triage` (CDL-47) | id, user_id, gmail_message_id, first_seen_at, status (`PENDING`, `DONE`, `FAILED`), attempts, priority, reported_run_id, reported_at; unique on user_id + gmail_message_id, because a Gmail ID is unique only within one mailbox |
| `day_review_item` (idea, CDL-48) | id, question_run_id, position, source_type (`CALENDAR`, `TASKS`, `USER`), provider_id, status (`UNANSWERED`, `DONE`, `IN_PROGRESS`, `BLOCKED`, `MOVED`), note, answered_at |
| `user_memory`, new field (idea, CDL-50) | rule: none, `NO_URGENT` or `MUTE` |
| `document` (idea, CDL-30) | id, user_id (empty for sample documents), title, version_date, origin |
| `document_chunk` (idea, CDL-30) | id, document_id, section, text, search_vector |
| `feedback` (CDL-35) | run_id, rating, comment, created_at |

## Retention
Local demo data only. Runs, spans and evidence details are kept after sign-out and disconnect. Excerpts are length-capped; deleting a run deletes its spans, steps and evidence. Deleting a document deletes its chunks. `email_triage` rows are deleted one day after their report and on disconnect; `day_review_item` rows after 30 days. A chat message can still name an email that was deleted in Gmail.

## Never stored
Access tokens in logs or traces, plaintext refresh tokens, full mailbox copies, API keys.
