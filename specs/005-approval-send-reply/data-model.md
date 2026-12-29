# Data Model: Send a Reply or a New Email after Approval

Migration `V9__approval.sql`. Constraints are also checked in code.

## approval
| Field | Rule |
|---|---|
| id | UUID, primary key |
| run_id | the run that waits; unique, deleted with the run |
| user_id | owner; every read and decision filters by it |
| action | `SEND_REPLY` or `SEND_NEW_EMAIL` (CDL-29 adds one) |
| fingerprint | 64 hex characters, see research R4; replaced when the user edited the content |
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

## run_step
A row with kind `CHANGE` and key `send-email`: `STARTED` before the request, `DONE` with the Gmail ID after it. Unique for each run.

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

Every change is one update with the expected state in its condition. A final state never changes.

## Record (`span`)
One row for each change of state and each tool call: name, decision, result, error code, time. Never recipient, subject or text; only the length
of the text, whether it is a reply or a new email, and whether the user edited it.
