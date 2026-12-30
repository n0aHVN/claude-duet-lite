# Data Model: Send an Email or Change the Calendar after Approval

Migrations `V9__approval.sql`, `V10__calendar_change.sql` (CDL-29), `V11__own_event.sql` (CDL-58) and `V12` (CDL-57). Constraints are also checked in code.

## approval
| Field | Rule |
|---|---|
| id | UUID, primary key |
| run_id | the run that waits; unique, deleted with the run |
| user_id | owner; every read and decision filters by it |
| action | `SEND_REPLY`, `SEND_NEW_EMAIL` or, from V10, `CHANGE_CALENDAR` |
| fingerprint | 64 hex characters, see research R4, for events R19; replaced when the user edited the content |
| from_brief | V10, default false; true only for `CHANGE_CALENDAR` |
| replaces_id | V11, the card that this one took the place of after a correction in the chat, otherwise empty |
| source_missing | V10, default false; true when the brief of this run missed a source, see research R20 |
| state | see below |
| created_at, expires_at | expires_at = created_at + `app.approval.valid-for` |
| decided_at | empty while `WAITING` |

## outgoing_email
| Field | Rule |
|---|---|
| approval_id | primary key, deleted with the approval |
| reply_to_message_id, thread_id | Gmail IDs of the answered email; both filled for a reply, both empty for a new email |
| recipient | the address only, 3 to 254 characters |
| recipient_name | as in the email, at most 200 characters, may be empty; always empty for a new email |
| subject | 1 to 500 characters, for a new email at most 200, no line break; replaced when the user edited it (new email only) |
| encrypted_text | text of 1 to 2,000 characters, encrypted with the key of the Google token |
| gmail_message_id, sent_at | only after sending |

Deleted on disconnect. The `approval` rows stay without content; a waiting one becomes `CANCELLED`.

## calendar_change (V10)
One row for each event of a card.

| Field | Rule |
|---|---|
| approval_id, position | primary key; position 1 to 5 in the order of the start; deleted with the approval |
| source_message_id | Gmail ID of the email that announces it; from V11 empty when the event comes from the user's own message |
| encrypted_values | JSON, encrypted with the key of the Google token, see below; replaced when the user edited it |
| fingerprint | 64 hex characters, see research R19 |
| ticked | true at first |
| state | `PROPOSED`, `STARTED`, `DONE`, `NOT_DONE`, `UNKNOWN` |
| reason | only for `NOT_DONE`: `ALREADY_THERE`, `REFUSED`, `NO_PERMISSION`, `CALENDAR_UNREADABLE`, `TOO_LATE`; for a move also `EVENT_CHANGED` |

Values: title (1 to 200 characters, one line), start and end (local date and time), zone (the one of the user), location (at most 200 characters, may be empty), description (written by
code), whether the end is a default, titles and times of events that overlap. All are shown on the card. An event that was not ticked stays `PROPOSED`.
Deleted on disconnect. The ID of the created event is not stored: it follows from the approval and the position (research R18).

**V12 (CDL-57)** adds `kind` (`CREATE`, default, or `MOVE`) and, for a move only, `event_id` and `event_version`. Its old start and end belong to the values.

## run_step
A row with kind `CHANGE` and key `send-email`: `STARTED` before the request, `DONE` with the Gmail ID after it. Unique for each run.
For events one row each, with the key `create-event-N` or `move-event-N`, N being the position.

## States of a card
| State | Meaning | Next | Status and stop reason of the run |
|---|---|---|---|
| `WAITING` | shown, can be approved until expires_at | all below | `WAITING_APPROVAL`, `APPROVAL_REQUIRED` |
| `SENDING` | approved, the request is going out | `SENT`, `FAILED`, `UNKNOWN` | unchanged |
| `SENT` | Gmail confirmed it or it was found | none | `COMPLETED`, `EMAIL_SENT` |
| `FAILED` | certainly not sent, see research R6 | none | `FAILED`, `EMAIL_NOT_SENT` |
| `UNKNOWN` | the user has to look in the Sent folder | none | `PARTIAL`, `EMAIL_UNKNOWN` |
| `DENIED` | the user pressed Deny | none | `COMPLETED`, `APPROVAL_DENIED` |
| `EXPIRED` | the time was over | none | `COMPLETED`, `APPROVAL_EXPIRED` |
| `REPLACED` | a newer card in the same conversation | none | `COMPLETED`, `APPROVAL_REPLACED` |
| `CANCELLED` | Google was disconnected | none | `COMPLETED`, `APPROVAL_CANCELLED` |

For events the same states mean: `SENDING` the approved events are being made; `SENT` every ticked event has a certain result and at least one is done; `FAILED`
none is done, all certain; `UNKNOWN` at least one is not known. The run then ends with:

| Result | Status and stop reason |
|---|---|
| all ticked events done | `COMPLETED`, `CALENDAR_CHANGED` |
| some done, all certain | `PARTIAL`, `CALENDAR_PARTLY_CHANGED` |
| none done, all certain | `FAILED`, `CALENDAR_NOT_CHANGED` |
| at least one not known | `PARTIAL`, `CALENDAR_UNKNOWN` |

With `source_missing` a `COMPLETED` becomes `PARTIAL`, and for a brief a `FAILED` too, because the brief itself is there.

Every change is one update with the expected state in its condition. A final state never changes.

## Record (`span`)
One row for each change of state and each tool call: name, decision, result, error code, time. Never recipient, subject or text; only the length
of the text, whether it is a reply or a new email, and whether the user edited it. For events: how many were proposed, ticked, edited and done, and the reasons.
Never a title, time, location or event ID.
