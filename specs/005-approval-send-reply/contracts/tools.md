# Contract: Tools

All belong to the caller `APPROVAL`. No model gets their description, and any other caller is refused with `PERMISSION_DENIED`.

| Tool | Arguments | Decision | Result |
|---|---|---|---|
| `gmail_send_reply` | message_id, thread_id, to, subject, text, approval_id | `ASK`: runs only through an approved call | ID of the sent email |
| `gmail_send_new` | to, subject, text, approval_id | `ASK`: runs only through an approved call | ID of the sent email |
| `gmail_find_sent` | approval_id, since | `ALLOW` | ID of the sent email, or nothing found |
| `calendar_create_event` (CDL-29) | approval_id, position, title, start, end, time_zone, location, description | `ASK`: runs only through an approved call | done |
| `calendar_find_event` (CDL-29) | event_id | `ALLOW` | found or not; since CDL-57 also start, end, version, created by the user, guests, repeated, all day |
| `calendar_list_events` (exists) | from, to, max_results | `ALLOW` | for the overlap check of the card and the search just before creating |
| `calendar_search_events` (CDL-57) | keywords, from, to, max_results | `ALLOW` | the events with these words, for the search of the event to move |
| `calendar_move_event` (CDL-57) | approval_id, position, event_id, version, start, end, time_zone | `ASK`: runs only through an approved call | done |

No tool has an argument for guests, and none deletes.

## Checks before an email is sent, in this order
1. The tool is on the list for this caller, and the arguments have the right form.
2. The card is in state `SENDING`, belongs to the user of the run, was approved before `expires_at` and less than 60 seconds ago, and its fingerprint
   equals the one of these arguments.
3. Google granted `gmail.send` and `gmail.readonly`.
4. No `send-email` row exists for this run; it is inserted now.
5. Reply: the answered email still exists, and its sender has the address `to`. New email: `to` stands in a message that the user typed in this
   conversation (research R12).

A failure of 1 to 5 sends nothing. The request goes out once, without a retry.

## Checks before an event is created or moved
1. and 2. as above, with the fingerprint of this event and the one of the whole card (research R19); the event is ticked.
3. Google granted `calendar.events`.
4. No row `create-event-N` or `move-event-N` exists for this run; it is inserted now.
5. Create: the same meeting is not in the calendar (research R17). Move: Google compares the version of the event (research R22).

A failure concerns only this event; the next one is still tried.

## Error codes
`PERMISSION_DENIED`, `INVALID_ARGUMENTS`, `NOT_FOUND`, and `CHANGED_MEANWHILE` for a move: certainly not sent or changed. `RESULT_UNKNOWN` and every other failure: unclear, so the app looks for the
mark of the email.

## Gmail requests of the app
The three reads of today, `messages.send` in one place, and the same reads for the check. In the calendar `events.list`, `events.get` and `events.insert`, with CDL-57 also
`events.patch`; each write in one method of `CalendarConnector`. A test reads the compiled code and fails for any other.
