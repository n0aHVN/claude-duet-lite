# Contract: Workflow `new-email` and Prompt `email-writing/v1`

## Routing (`request-analysis/v5`)
- New intent `NEW_EMAIL` and workflow `new-email`: write an email to somebody, or change such an email that waits on a card.
- The prompt is told which card waits: `reply`, `new email` or `none`. So "make it shorter" and "yes, send it" reach the right workflow.
- A new email needs no source, so the question "email or calendar?" is not asked.
- `NOT_SUPPORTED` keeps: forwarding, deleting email, changing or deleting events, inviting people.

## Stages
| Stage | Ends the run with |
|---|---|
| 1. Permission to send | `FAILED`, `SENDING_NOT_ALLOWED` |
| 2. Write (below) | a question, a hint to the card, or `EMAIL_NOT_POSSIBLE` |
| 3. Code selects the address (research R12) | a question for the address |
| 4. Save the card; an older waiting card becomes `REPLACED` | `WAITING_APPROVAL`, `APPROVAL_REQUIRED` |

## Model input
Only: the messages that the user wrote for this email (the newest one and those that it answers or changes), the subject and text of a waiting card for a
new email, and the current date. Never: answers of the app, emails, events, sources, or typed addresses of other requests.

## Model output
```json
{ "action": "WRITE | ASK_WHAT | USE_CARD | NEEDS_MAILBOX | NOT_POSSIBLE", "person": "Lan, or none", "subject": "…", "text": "…" }
```
- `person` is the name of the recipient as the user wrote it. It must stand in the newest messages, or it counts as none. It is never an address.
- `subject` has 1 to 200 characters without a line break and `text` 1 to 2,000 for `WRITE`; both are `none` otherwise.
- `NEEDS_MAILBOX`: the user asked for content of an email or event. `NOT_POSSIBLE`: copy, attachment, later time, several recipients.
- One correction; then the run ends as `STAGE_FAILED`.
