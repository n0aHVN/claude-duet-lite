# Data Model: Google Connectors and Tool Access

Migration `V2__connection_and_audit.sql` (CDL-8). `V1` is not changed.

## Tables

**`app_user`**
| Field | Rules |
|---|---|
| `id` | UUID, primary key |
| `google_subject` | required, unique; Google's stable user ID |
| `email` | required; for display only, never for matching |
| `created_at` | required |

**`oauth_credential`**: the Google connection, at most one row in total
| Field | Rules |
|---|---|
| `user_id` | primary key, references `app_user` |
| `singleton` | always `true`, unique: enforces one connection (FR-007) |
| `encrypted_refresh_token` | bytes, required; AES-256-GCM |
| `granted_scopes` | required; what Google actually granted |
| `status` | `ACTIVE` or `REAUTH_REQUIRED` |
| `connected_at`, `updated_at` | required |

**`run`**: created now, filled by later tickets
| Field | Rules |
|---|---|
| `id`, `user_id` | required |
| `request` | required |
| `status` | null while running, else `COMPLETED`, `PARTIAL`, `WAITING_APPROVAL`, `FAILED`, `LIMIT_REACHED` |
| `stop_reason`, `prompt_version`, `model_id`, `tokens`, `cost` | optional |
| `started_at`, `finished_at` | start required |

`prompt_version` and `model_id` are removed again by `V3` in
[spec 002](../002-prompts-routing/data-model.md) (CDL-14), which records them per model call instead.

**`span`**: the audit entry
| Field | Rules |
|---|---|
| `id`, `run_id` | required; deleted with the run |
| `type`, `name` | required, such as `TOOL` and `gmail_search_messages` |
| `sanitized_args` | JSON; see below |
| `decision` | `ALLOW` or `DENY` |
| `outcome`, `error_code` | outcome required |
| `duration_ms`, `created_at` | required |

`sanitized_args` keeps dates, limits and which fields were used. Keywords, senders and message IDs are
replaced by their length.

**`spring_session`, `spring_session_attributes`**: Spring Session's own PostgreSQL script, copied into
the migration. Holds user ID and email, never Google tokens. During sign-in it briefly holds the
one-time login state.

## Connection states

```mermaid
stateDiagram-v2
  [*] --> ACTIVE: sign in
  ACTIVE --> ACTIVE: sign in again, same account
  ACTIVE --> REAUTH_REQUIRED: Google refuses the refresh token
  REAUTH_REQUIRED --> ACTIVE: sign in again
  ACTIVE --> [*]: disconnect
  REAUTH_REQUIRED --> [*]: disconnect
```

Disconnect deletes the `oauth_credential` row and all sessions. `app_user` and runs stay.

## In memory only
- **Access token**: value and expiry; lost on restart and fetched again.
- **Evidence record**: `source_id` (`gmail:<id>` or `calendar:<id>`), `source_type`, `provider_id`,
  `retrieved_at`, `excerpt` (up to 500 characters), `metadata`, `missing_fields`. The `evidence` table
  comes with CDL-18.
