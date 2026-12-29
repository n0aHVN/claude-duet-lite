# Contract: REST API

All calls need a session and the CSRF token, as today.

## Card
Part of the answer of `POST /api/runs`, `POST /api/runs/{id}/resume` and of each message of `GET /api/conversations/latest`, as `card`, or null:

```json
{
  "id": "…", "kind": "REPLY | NEW_EMAIL", "state": "WAITING",
  "recipient": "lan@example.com", "recipientName": "Lan", "subject": "Re: Alpha Testing",
  "text": "I can join at 22:00.", "answers": "Email from Lan <lan@example.com>, \"Alpha Testing\", 2026-12-29 13:47",
  "warning": null, "expiresAt": "2026-12-29T15:20:00Z", "decidedAt": null
}
```

`answers` is null for a new email. `warning` is `NO_REPLY_ADDRESS` or null. After a disconnect `recipient`, `subject` and `text` are null.

## `POST /api/approvals/{id}/approve`
Body: `{"text": "the text as shown", "subject": "only for a new email"}`. Sends once. Returns after the result is known.

| Status | Body | When |
|---|---|---|
| 200 | the card with its new state | sent, not sent or not known; also when it was decided or expired before, and then nothing is sent |
| 400 | `{"code": "INVALID_TEXT"}` | empty, longer than 2,000 characters or with the character NUL; the card still waits |
| 400 | `{"code": "INVALID_SUBJECT"}` | new email: missing, empty, longer than 200 characters or with a line break; reply: any subject; the card still waits |
| 404 | `{"code": "APPROVAL_NOT_FOUND"}` | unknown, or of another user |

## `POST /api/approvals/{id}/deny`
No body. 200 with the card, 404 as above. A card that was decided before stays as it is.

## `GET /api/connection`
New field `sending`: `GRANTED` or `MISSING`.
