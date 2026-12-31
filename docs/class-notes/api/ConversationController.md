# ConversationController

[Back to the index](../README.md)

[ConversationController.java](../../../backend/src/main/java/com/claudeduet/api/ConversationController.java) · REST controller (package `api`)

## 1. Purpose

- Exists to: give the chat its conversation when the page loads.
- Solves: the messages are no longer lost with a reload.

## 2. Responsibilities

1. Return the latest conversation of the signed-in user, with the cards of its emails.
2. Answer 204 when there is none.

## 3. Key Methods

| Method | What it does |
|---|---|
| `latest()` | `GET /api/conversations/latest` |

### Example

```json
{ "id": "c1", "messages": [
  { "runId": "r1", "request": "Who sent it?", "reply": "Lan sent it. …", "status": "COMPLETED", "stopReason": "ANSWERED",
    "route": { "selectedPattern": "ANSWER_FROM_CONTEXT", "workflow": null, "reason": "The saved details answer this" },
    "canContinue": false, "workers": [] }
] }
```

## 4. Dependencies

- Uses: `ConversationService`, `ApprovalService`, `MessageResponse`, `WorkerResponse`.
- Called by: the chat page, on the server side of Next.js.
- Collaborates with: `RunController`, which takes new messages, and `MessageController`, which gives those of the app.

## 5. Position in Workflow

- Called when: the chat page loads.
- Gets data from: `ConversationService`.
- Gives data to: the frontend.

## 6. Important Notes

- Business rules: the user comes from the session, never from the request.
- Design patterns: thin controller.
- Things to be careful about: a message whose run never ended has no reply and no status. `canContinue` is true only for the newest interrupted message; the chat then shows the restart icon.

## 7. My Understanding

It hands the open notebook back to its owner.
