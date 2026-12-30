# Contract: Workflow `email-event`, the Event Step of the Brief and Prompt `meeting-reading/v1`

## Routing (`request-analysis/v7`)
- New intent `EMAIL_EVENT` and workflow `email-event`: put a meeting of an email into the calendar, answer the question for its missing date or time, or
  move an event because an email says so. One prompt version serves CDL-29 and CDL-57.
- New intent `OWN_EVENT`: create, move or change an event that no email is about, such as "add lunch on Friday". Code declines it and gives the reason.
- "What is on my calendar?" stays a question. `NOT_SUPPORTED` keeps: forwarding, deleting email, deleting events, inviting people.
- The prompt is told when a card for events waits, so "yes, create it" leads to the hint to use the card.

## Stages of `email-event`
| Stage | Ends the run with |
|---|---|
| 1. Permission to create events | `FAILED`, `CREATING_NOT_ALLOWED` |
| 2. Find and open the one email, as for a reply | a question which email, or `NOT_FOUND` |
| 3. Read the meeting (below) | a question for date or start, or "this email has no meeting" |
| 4. Code checks values and calendar (research R16, R17) | "already in the calendar", "over", or the calendar cannot be read |
| 5. Save the card | `WAITING_APPROVAL`, `APPROVAL_REQUIRED` |

## Event step of the brief
After the text of `daily-brief` is ready: stages 1, 3, 4 and 5 for all emails that the brief opened, in one model call. Not for `urgent-emails`.
A problem in this step adds one line below the brief and changes nothing else.

## Model input
Per email: label, sender, subject, day and weekday of sending, text as in the brief. A table of 21 days with their weekdays, from the day of the oldest email.
For `email-event` also the newest message of the user and the question that it answers. Email text is marked as untrusted data.

## Model output
```json
{ "meetings": [ {
  "email": "S1", "title": "Alpha meeting", "date": "2026-12-31 or none", "date_words": "tomorrow", "weekday": "THURSDAY or none",
  "start": "10:00 or none", "end": "11:00 or none", "time_words": "at 10:00", "other_zone": false, "location": "Room 3 or none",
  "change": "NEW | MOVED | CANCELLED", "old_date": "none", "old_start": "none"
} ] }
```
- At most 10 meetings; an empty list is a normal answer. One correction, then the step ends as failed.
- `date_words`, `time_words`, `location` and each word of `title` must stand in the email or in the message of the user. A wrong `location` is dropped; any
  other miss counts as an unclear value, so the app asks.
- `other_zone` is true when the email gives its time in another time zone. Then the time is unclear, unless the user gave it.
- `CANCELLED` leads to one line that says so and to no proposal. `MOVED` leads to one line with both times; with CDL-57 it can lead to a move.
