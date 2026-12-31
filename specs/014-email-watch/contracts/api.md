# Contract: API and Chat Page

All calls need the session of the user. Changes need the CSRF token, as everywhere.

## App messages (CDL-47)

`GET /api/messages`: app messages that were not shown yet, oldest first, at most 50.

```json
[{"conversationId": "…", "message": {"runId": "…", "request": null, "reply": "Urgent: …", "status": "COMPLETED",
  "stopReason": "URGENT_EMAIL", "sentAt": "2026-12-30T09:05:20Z", "unread": true, "sources": [], "card": null}}]
```

`POST /api/messages/{runId}/read`: 204, also when it was marked before. 404 when the user has no such app message.

`GET /api/conversations/latest`: each message also has `sentAt` and `unread`; `request` is null for an app message. It returns the newest 100.

`POST /api/runs/{runId}/resume`: 404 for a run of the timer.

## Reply to an app message (CDL-49)

`POST /api/runs`: new optional field `replyTo`, the `runId` of an app message in the same conversation. 400 `INVALID_REPLY` when it does not
exist, belongs to somebody else, is no app message or is in another conversation. The answer is the same in all four cases.

## Page

| Situation | Behaviour |
|---|---|
| Asking | Every 5 seconds while the page is visible, and when it becomes visible again |
| New message, own conversation | Added at the end; while a message of the user is on its way, directly before that one |
| Seen | Marked as read once the visible page has shown it; the mark "New" stays until the next load |
| Text box | Neither text, cursor nor scroll position of a user who has scrolled up changes |
| Failed send | Removes only the user's message |
| "New conversation" pressed, nothing sent | A line "There is a new message in your last conversation" with a button that opens it |
| No conversation yet | The page shows the conversation that the message started |
| An unanswered message of the user with app messages after it | Still shown as waiting |
| Label | "Urgent", "Hourly update" or "Notice", with the time |
| Reply (CDL-49) | Button on each app message; above the text box "Replying to: Urgent, 09:05" with a button to undo; ends on sending; a failed send brings it back |
