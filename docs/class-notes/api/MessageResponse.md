# MessageResponse

[Back to the index](../README.md)

[MessageResponse.java](../../../backend/src/main/java/com/claudeduet/api/MessageResponse.java) · record (package `api`)

## 1. Purpose

- Exists to: describe one message of the chat for the page.
- Solves: a loaded and an arriving message look the same.

## 2. Responsibilities

1. Hold request, reply, route, sources, helpers and card.
2. Say when it was sent and whether it is an unread app message.

## 3. Key Methods

| Method | What it does |
|---|---|
| `of()` | Builds it from a `Result` |

### Example

| Field | Message of the user | App message |
|---|---|---|
| `request` | What is my latest email? | null |
| `sentAt` | when it was sent | when it appeared in the chat |
| `unread` | false | true until a page has shown it |

## 4. Dependencies

- Uses: `SourceResponse`, `WorkerResponse`, `CardResponse`.
- Called by: `ConversationController`, `MessageController`.
- Collaborates with: `Run`, `RouteDecision`.

## 5. Position in Workflow

- Called when: the page loads or asks for new messages.
- Gets data from: `RunService.Result`.
- Gives data to: the chat page.

## 6. Important Notes

- Business rules: it holds only what the page shows.
- Design patterns: data transfer object.
- Things to be careful about: a new field needs its counterpart in `frontend/lib/api.ts`.

## 7. My Understanding

It is the envelope for one message.
