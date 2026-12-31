# Data Model: Email Watch

Migration `V13__email_watch.sql`. CDL-49 adds nothing.

## `run`, changed

| Field | Rule |
|---|---|
| request | may be empty, but only with a `schedule_key` (check constraint) |
| schedule_key | text, empty for a request of the user; unique with `user_id` |
| read_at | when the page showed an app message; only with a `schedule_key` |
| conversation_id | empty until a run of the timer becomes a message; set at most once |

Keys: `email-check:2026-12-30T09:05:12Z` (start of the check, with `#2` and so on for further parts of a catch-up),
`email-notice:…` in the same form, and `email-digest:2026-12-30T12:00` (the minute at which it was due, in the user's time zone, so that a
shorter interval works too).

An **app message** is a run with a `schedule_key` and a `conversation_id`.

| Stop reason | Status | In the chat |
|---|---|---|
| `URGENT_EMAIL` | `COMPLETED` | yes, "Urgent" |
| `HOURLY_UPDATE` | `COMPLETED`, or `PARTIAL` when code wrote the list | yes, "Hourly update" |
| `WATCH_NOTICE` | `COMPLETED` | yes, "Notice" |
| `NOTHING_URGENT` | `COMPLETED` | no |
| `RETRIEVAL_FAILED`, `MODEL_FAILED`, a limit, `INTERRUPTED` | `FAILED` or `LIMIT_REACHED` | no |

Each of these runs has a `route_decision`: no recommendation, selected `WORKFLOW`, workflow `email-check` or `email-digest`, reason
"Started by a signal of Gmail" or "Started by the timer".

## `email_watch`, new

| Field | Rule |
|---|---|
| user_id | primary key, `app_user` |
| started_at | time of the very first check; no older email counts |
| checked_until | email up to here has been looked at |
| last_error_code | failure that was reported last (Gmail, signals or model), empty when everything works |

There is no switch in the table: the setting `app.watch.enabled` decides (FR-001).

## `email_triage`, new

| Field | Rule |
|---|---|
| id | UUID |
| user_id, gmail_message_id | unique together |
| received_at | for the order; empty when Gmail gave no date, then `found_at` counts |
| found_at | when the check found it |
| urgent_only | true when a catch-up found it, or when it was still open at a catch-up |
| status | `NEW`, `WAITING`, `FAILED`, `DONE` |
| attempts | failed rankings, 0 to 3 |
| reported_run_id | message that reported it, `run`, empty on delete |
| done_at | set exactly when the status is `DONE` |

No sender, subject or text: these and the priority are in `email` (ADR 0011).

```text
NEW --ranked--> WAITING --reported, gone from Gmail, or not urgent with urgent_only--> DONE --1 day--> deleted
 \--3 failed tries--> FAILED --listed as not classified, or gone--> DONE
```

- `WAITING` and high: reported by the same check, or by the next one when Gmail failed in between.
- `WAITING` and normal or low: waits for the hourly message, unless `urgent_only`.
- `WAITING` without a kept priority, for example after the encryption key changed: back to `NEW`, with one try added.
- Disconnecting deletes the rows of both tables for the user.
