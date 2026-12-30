# Contract: Workflow `own-event` and Prompt `own-event-reading/v1` (CDL-58)

## Routing (`request-analysis/v8`)
- `OWN_EVENT` now means: put an event in the calendar that the user describes, without naming an email. Also the answer to the question for its day or time, and a change of such an event
  while its card waits. It leads to the workflow `own-event`.
- A request without an email, a day and a time, such as "Add the Sigma meeting to my calendar", is `OWN_EVENT` too; the workflow looks for an email itself.
- `EMAIL_EVENT` stays for a request that names an email or follows a reply about one.
- Moving, changing or deleting an event that is in the calendar, and inviting people, is `NOT_SUPPORTED`. A repeated or all-day event stays `OWN_EVENT`, and the workflow declines it.
- Several events in one message are one request.
- `waiting_card` tells `events from an email` and `events from the user's message` apart.

## Stages
| Stage | Ends the run with |
|---|---|
| 1. Permission to create events | `FAILED`, `CREATING_NOT_ALLOWED` |
| 2. Read the typed messages (below) | "yes, create it" while a card waits: `COMPLETED`, `USE_CARD`. Nothing to add: a question what to add |
| 3. Neither day nor time, and no answer to a question: look for an email (research R24) | what `email-event` gives, when an email with a meeting fits |
| 4. Code merges a correction (research R25) and checks values and calendar (R16, R17) | a question for the day or start or which event is meant, or `NO_EVENT` with the reason |
| 5. Save the card | `WAITING_APPROVAL`, `APPROVAL_REQUIRED` |

A correction when no such card waits any more (approved, denied or expired) changes nothing: `NO_EVENT`, and the app says that it cannot change an event in the calendar.

A message with a clear and an unclear event gives a card with the clear one and the question about the other.

## Model input
Now, a table of 21 days with weekdays, the earlier typed messages, the waiting events from such messages with labels (`W1` …), and the newest message. Nothing else.

## Model output
```json
{ "events": [ {
  "changes": "W1, none or unclear", "title": "lunch", "date": "2027-01-01 or none", "date_words": "on Friday", "weekday": "FRIDAY or none",
  "start": "12:00 or none", "end": "13:00 or none", "time_words": "at 12:00", "location": "none", "kind": "SINGLE | REPEATED | ALL_DAY"
} ] }
```
- At most 10 events; an empty list is a normal answer. One correction, then the step ends as failed.
- For a change, every value that stays the same is `none`.
- `date_words`, `time_words`, `location` and each word of `title` must stand in the typed messages. Words of a title that do not stand there are left out.
- "At 7" is 07:00. The first letter of a title becomes a capital letter.
