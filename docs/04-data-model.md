# Data Model

Status: Draft. Tables are created by Flyway starting with CDL-8.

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
| `oauth_credential` | user_id, encrypted_refresh_token, scopes |
| `run` | id, user_id, request, status, stop_reason, prompt_version, model_id, tokens, cost, timestamps |
| `route_decision` | run_id, recommended_pattern, selected_pattern, reason, confidence |
| `span` | run_id, type, name, sanitized_args, decision, duration_ms, error_code |
| `evidence` | run_id, source_id, source_type, provider_id, excerpt, retrieved_at |
| `approval` | run_id, user_id, action_fingerprint, status, expires_at |

## Retention
Local demo data only. Excerpts are length-capped; deleting a run deletes its spans and evidence.

## Never stored
Access tokens in logs or traces, plaintext refresh tokens, full mailbox copies, API keys.
