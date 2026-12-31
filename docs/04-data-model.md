# Data Model

Status: `app_user`, `oauth_credential`, `run`, `span` and the session tables are built (CDL-8, migration `V2`), and so are `route_decision` (CDL-14, `V3`), `conversation` and `evidence` (CDL-52, `V4`). `V5` adds `ASK` to `span.decision` (CDL-17). `approval` and `outgoing_email` are built (CDL-55, `V9`), and `calendar_change` (CDL-29, `V10`). `V11` allows an event without a source email and adds `approval.replaces_id` (CDL-58). `V12` lets a line of a card move an event (CDL-57). The rest is planned.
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
| `evidence` | run_id, position, source_id, source_type, provider_id, retrieved_at, and sender, subject and time of an email or title, start and end of an event; never the text |
| `evidence_passage` (CDL-18) | run_id, position of the source, start, length: which characters of an email support the answer; never the words |
| `email` (CDL-53) | id, user_id, gmail_message_id, gmail_thread_id, sender, subject, received_at, encrypted_preview, encrypted_text (empty until the email is opened), text_cut, priority, priority_reason, uncertain, suspicious, quote_start and quote_length (where the reason is in the text), rubric_version, first_read_at, expires_at (always empty until CDL-54); unique on user_id + gmail_message_id, because a Gmail ID is unique only within one mailbox. See [ADR 0011](adr/0011-keep-email-text.md) |
| `approval` | id, run_id (one card for each run), user_id, action (`SEND_REPLY`, `SEND_NEW_EMAIL`, `CHANGE_CALENDAR`), from_brief and source_missing (a card below a brief, and whether that brief missed a source), replaces_id (the card that this one corrects, only for events), fingerprint, state (`WAITING`, `SENDING`, `SENT`, `FAILED`, `UNKNOWN`, `DENIED`, `EXPIRED`, `REPLACED`, `CANCELLED`), created_at, expires_at, decided_at |
| `span`, type `TOOL` | one tool call, also a refused one: dates, limits and flags; only the length of search words, senders and message IDs |
| `span`, type `MODEL_CALL` | prompt name, version and hash, model, tokens and cost of one model call; effort is planned (CDL-34) |
| `run_step` (CDL-31) | run_id, step_key, kind (`MODEL`, `READ` or `CHANGE`), status, prompt_hash, result, created_at; unique on run_id + step_key, used as the idempotency key. A read holds only the IDs that it found or an error code. An answer of the model is kept as it is and can hold a few words of an email, such as a quote. Both are deleted when the run ends, 23 hours after the last step, or at the next start. A `CHANGE` row stays with the ID of what was made |
| `user_memory` (CDL-37) | user_id, sender, note, source, updated_at; unique on user_id + sender |
| `run`, new fields (CDL-47) | schedule_key (unique per user, empty for a request of the user), read_at; `request` may be empty only with a schedule_key |
| `email_watch` (CDL-47) | user_id, started_at, checked_until, last_error_code. A setting turns the watch off, not a field |
| `email_triage` (CDL-47) | id, user_id, gmail_message_id, received_at, found_at, urgent_only, status (`NEW`, `WAITING`, `FAILED`, `DONE`), attempts, reported_run_id, done_at; unique on user_id + gmail_message_id. The priority is in `email`. Deleted one day after it is done |
| `day_review_item` (idea, CDL-48) | id, question_run_id, position, source_type (`CALENDAR`, `TASKS`, `USER`), provider_id, status (`UNANSWERED`, `DONE`, `IN_PROGRESS`, `BLOCKED`, `MOVED`), note, answered_at |
| `user_memory`, new field (idea, CDL-50) | rule: none, `NO_URGENT` or `MUTE` |
| `outgoing_email` | approval_id, reply_to_message_id and thread_id (both empty for a new email), recipient, recipient_name, subject, encrypted_text, gmail_message_id and sent_at after sending. Deleted on disconnect; the approval stays |
| `calendar_change` (CDL-29) | approval_id, position (1 to 5), source_message_id (empty for an event from the user's own message), kind (`CREATE` or `MOVE`), event_id and event_version (only for a move), encrypted_values (title, times, for a move also the old times, zone, place, description), fingerprint, ticked, state (`PROPOSED`, `STARTED`, `DONE`, `NOT_DONE`, `UNKNOWN`), reason when it was not done. One row for each event of a card. Deleted on disconnect |
| `document` (idea, CDL-30) | id, user_id (empty for sample documents), title, version_date, origin |
| `document_chunk` (idea, CDL-30) | id, document_id, section, text, search_vector |
| `feedback` (CDL-35) | run_id, rating, comment, created_at |

## Retention
Local demo data only. Runs, spans and evidence details are kept after sign-out and disconnect. Excerpts are length-capped; deleting a run deletes its spans, steps and evidence. Deleting a document deletes its chunks. `email` rows are deleted on disconnect and when Gmail says that the email is gone, but not by age (CDL-54). `email_triage` rows are deleted one day after their report and on disconnect; `day_review_item` rows after 30 days. A chat message can still name an email that was deleted in Gmail.

## Never stored
Access tokens in logs or traces, plaintext refresh tokens, copies of email that the app did not read, email in spam or trash, API keys.
