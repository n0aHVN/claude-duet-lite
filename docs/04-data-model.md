# Data Model

Status: `app_user`, `oauth_credential`, `run`, `span` and the session tables are built (CDL-8, migration `V2`). The rest is planned.
Field rules: [data model for connectors](../specs/001-connectors-mcp/data-model.md).

```mermaid
erDiagram
  APP_USER ||--o| OAUTH_CREDENTIAL : has
  APP_USER ||--o{ RUN : starts
  RUN ||--|| ROUTE_DECISION : records
  RUN ||--o{ SPAN : traces
  RUN ||--o{ EVIDENCE : collects
  RUN ||--o{ APPROVAL : requests
  RUN ||--o{ RUN_STEP : saves
  RUN ||--o{ FEEDBACK : receives
  APP_USER ||--o{ USER_MEMORY : keeps
  APP_USER |o--o{ DOCUMENT : uploads
  DOCUMENT ||--o{ DOCUMENT_CHUNK : contains
```

| Table | Key fields |
|---|---|
| `app_user` | id, google_subject, email |
| `oauth_credential` | user_id, singleton, encrypted_refresh_token, granted_scopes, status, timestamps; at most one row |
| `spring_session`, `spring_session_attributes` | Browser sessions: user ID and email, no Google tokens |
| `run` | id, user_id, request, status, stop_reason, prompt_version, model_id, tokens, cost, timestamps |
| `route_decision` | run_id, recommended_pattern, selected_pattern, reason, confidence |
| `span` | run_id, type, name, sanitized_args, decision, duration_ms, error_code |
| `evidence` | run_id, source_id, source_type, provider_id, excerpt, retrieved_at |
| `approval` | run_id, user_id, action_fingerprint, status, expires_at |
| `run`, new columns (CDL-12) | prompt_hash, effort |
| `run_step` (CDL-31) | run_id, step, status, saved_result; unique on run_id + step, used as the idempotency key |
| `user_memory` (CDL-37) | user_id, sender, note, source, updated_at; unique on user_id + sender |
| `document` (CDL-30) | id, user_id (empty for sample documents), title, version_date, origin |
| `document_chunk` (CDL-30) | id, document_id, section, text, search_vector |
| `feedback` (CDL-35) | run_id, rating, comment, created_at |

## Retention
Local demo data only. Runs and spans are kept after sign-out and disconnect. Excerpts are length-capped; deleting a run deletes its spans, steps and evidence. Deleting a document deletes its chunks.

## Never stored
Access tokens in logs or traces, plaintext refresh tokens, full mailbox copies, API keys.
