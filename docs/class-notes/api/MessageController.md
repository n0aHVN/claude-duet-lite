# MessageController

[Back to the index](../README.md)

[MessageController.java](../../../backend/src/main/java/com/claudeduet/api/MessageController.java) · `@RestController`

## 1. Purpose

- Exists to: give an open page the messages that the app wrote itself.
- Solves: the page shows an urgent message without a reload.

## 2. Responsibilities

1. Return the app messages that no page has shown yet.
2. Remember that a page has shown one.

## 3. Key Methods

| Method | What it does |
|---|---|
| `unread()` | `GET /api/messages`, oldest first, at most 50 |
| `read()` | `POST /api/messages/{runId}/read`: 204, also the second time; 404 when the user has no such app message |

### Example

```json
[{"conversationId":"…","message":{"runId":"…","request":null,"reply":"Urgent: …","unread":true}}]
```

## 4. Dependencies

- Uses: `ConversationService`, `RunRepository`, `MessageResponse`.
- Called by: the chat page every 5 seconds, on the server side of Next.js.
- Collaborates with: `ConversationController`, which gives the whole conversation.

## 5. Position in Workflow

- Called when: a page is open and visible.
- Gets data from: `ConversationService`.
- Gives data to: the chat page.

## 6. Important Notes

- Business rules: the user comes from the session, never from the request.
- Design patterns: REST controller without rules.
- Things to be careful about: a message of somebody else gets the same 404 as one that does not exist.

## 7. My Understanding

It is the mailbox slot between the watch and the page.
