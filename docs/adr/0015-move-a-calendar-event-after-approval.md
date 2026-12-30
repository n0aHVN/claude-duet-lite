# 0015. Move a calendar event after approval

Status: Accepted (2026-12-30). Extends [ADR 0006](0006-calendar-event-creation.md).

## Context
ADR 0006 allows only new events. When an email says that a meeting was moved, a new event would leave the old one in the calendar, and the user would have to delete it. The owner first thought of deleting the old event and creating a new one after approval.

## Decision
- **Change the time, do not delete and create.** One write tool, `calendar_move_event`, with the decision `ASK`, changes start and end of one existing event and nothing else. Events are never deleted.
- **Only own events without guests.** The event must be in the main calendar, created by the user, without guests, not repeated, not all day and not over. For every other event the app shows both times and the user moves it in Google Calendar.
- **Code finds the event.** The email gives the title and, when it names it, the old time. Code looks for it in the calendar. Exactly one event must fit; otherwise nothing is moved.
- **The same card.** The card of ADR 0006 lists new events and moves together. A move shows the old and the new time and the sender of the email. One press on Approve, one result for each line, no automatic retry.
- **Checked again just before.** If the event was changed, moved or deleted after the card appeared, nothing happens to it.

## Considered and not adopted
| Option | Why not |
|---|---|
| Delete the old event and create a new one | Two steps; if the second one fails, the meeting is lost. Links and notes of the event are lost too |
| Only show both times | Safest, but the user does the work. It stays the answer for events with guests |
| Create the new event and keep the old one | The meeting is in the calendar twice |
| Move events with guests | Changes the meeting for other people, and Google may inform them |

## Consequences
- An email that lies about a new time can now lead to a wrong move, when the user approves without checking the sender. The card shows the sender and both times, and the event still exists, so the user can move it back.
- The permission `calendar.events` of CDL-29 is enough. It also permits deleting, so a test must prove that no such call exists.
- The constitution changes to 5.0.0, because a control that must not be cut is redefined.
- Built as CDL-57 right after CDL-29.
