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

## Retention
Local demo data only. Runs and spans are kept after sign-out and disconnect. Excerpts are length-capped; deleting a run deletes its spans and evidence.

## Never stored
Access tokens in logs or traces, plaintext refresh tokens, full mailbox copies, API keys.
