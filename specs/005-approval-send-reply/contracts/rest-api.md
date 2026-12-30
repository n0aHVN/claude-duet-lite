# Contract: REST API

All calls need a session and the CSRF token, as today.

## Card
Part of the answer of `POST /api/runs`, `POST /api/runs/{id}/resume` and of each message of `GET /api/conversations/latest`, as `card`, or null:

```json
{
  "id": "…", "kind": "REPLY | NEW_EMAIL | EVENTS", "state": "WAITING",
  "recipient": "lan@example.com", "recipientName": "Lan", "subject": "Re: Alpha Testing",
  "text": "I can join at 22:00.", "answers": "Email from Lan <lan@example.com>, \"Alpha Testing\", 2026-12-29 13:47",
  "warning": null, "events": null, "fromBrief": false, "replaces": null, "expiresAt": "2026-12-29T15:20:00Z", "decidedAt": null
}
```

`answers` is null for a new email. `warning` is `NO_REPLY_ADDRESS` or null. After a disconnect `recipient`, `subject` and `text` are null.

For `EVENTS` the fields of the email are null, and `events` holds 1 to 5 entries (an empty list after a disconnect). `fromBrief` is true for a card below a brief:

```json
{
  "position": 1, "kind": "CREATE", "ticked": true,
  "title": "Alpha meeting", "start": "2026-12-31T10:00", "end": "2026-12-31T11:00", "zone": "Asia/Ho_Chi_Minh", "endIsDefault": true,
  "location": "Room 3", "description": "From the email \"Alpha\" of Lan, 30/12/2026.",
  "source": "Email from Lan <lan@example.com>, \"Alpha\", 2026-12-30 09:12", "sourcePosition": 1,
  "overlaps": [{"title": "Design review", "start": "2026-12-31T10:30", "end": "2026-12-31T11:30"}],
  "state": "PROPOSED | STARTED | DONE | NOT_DONE | UNKNOWN", "reason": null
}
```

For an event from the user's own message (CDL-58) `source` and `sourcePosition` are null, and `description` says "From your message in the chat, 30/12/2026." `replaces` is the ID of the card that this
one took the place of, otherwise null.
`sourcePosition` is the number of the email among the sources of the run, and opens it as any other source. With CDL-57 `kind` can also be `MOVE`, and `oldStart` and `oldEnd` are added.

## `POST /api/approvals/{id}/approve`
Body: `{"text": "the text as shown", "subject": "only for a new email"}`. Sends once. Returns after the result is known.

| Status | Body | When |
|---|---|---|
| 200 | the card with its new state | sent, not sent or not known; also when it was decided or expired before, and then nothing is sent |
| 400 | `{"code": "INVALID_TEXT"}` | empty, longer than 2,000 characters or with the character NUL; the card still waits |
| 400 | `{"code": "INVALID_SUBJECT"}` | new email: missing, empty, longer than 200 characters or with a line break; reply: any subject; the card still waits |
| 404 | `{"code": "APPROVAL_NOT_FOUND"}` | unknown, or of another user |

For `EVENTS` the body holds only the ticked events, and `text` and `subject` are refused:
`{"events": [{"position": 1, "title": "…", "start": "2026-12-31T10:00", "end": "2026-12-31T10:30", "location": "…"}]}`

| Status | Body | When |
|---|---|---|
| 200 | the card with its state and the result of each event | as above |
| 400 | `{"code": "INVALID_EVENTS", "problems": [{"position": 1, "code": "END_BEFORE_START"}]}` | nothing ticked, an unknown or repeated position, or a value that fails FR-033; the card still waits |

Problem codes: `NOTHING_TICKED`, `UNKNOWN_POSITION`, `TITLE`, `LOCATION`, `TIME_NOT_REAL`, `IN_THE_PAST`, `TOO_FAR`, `END_BEFORE_START`, `TOO_LONG`, `NOT_EDITABLE`
(title or location of a move, only with CDL-57).
A body that does not fit the kind of the card gives 400 `INVALID_REQUEST`.

## `POST /api/approvals/{id}/check`
Only for a waiting card of kind `EVENTS`. The page calls it after a change of a time. Same body as Approve. Reads the calendar, saves and changes nothing.
200: `{"events": [{"position": 1, "problem": null, "checked": true, "overlaps": […]}]}`. `checked` is false when the calendar cannot be read. 404 as above.
A POST, so that titles and times do not stand in an address or a log.

## `POST /api/approvals/{id}/deny`
No body. 200 with the card, 404 as above. A card that was decided before stays as it is.

## `GET /api/connection`
New fields `sending` and, with CDL-29, `creating`: `GRANTED` or `MISSING`.
