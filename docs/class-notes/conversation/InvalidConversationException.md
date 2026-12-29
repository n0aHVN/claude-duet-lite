# InvalidConversationException

[Back to the index](../README.md)

[InvalidConversationException.java](../../../backend/src/main/java/com/claudeduet/conversation/InvalidConversationException.java) · exception (package `conversation`)

## 1. Purpose

- Exists to: refuse a message for a conversation that this user does not have.
- Solves: nobody can read or continue the conversation of another user.

## 2. Responsibilities

1. Say that the conversation is not valid, without saying whether it exists.

## 3. Key Methods

| Method | What it does |
|---|---|
| `InvalidConversationException()` | Has one fixed message |

### Example

```text
POST /api/runs {"request": "Who sent it?", "conversationId": "<of another user>"}
→ 400 {"code": "INVALID_CONVERSATION"}
```

## 4. Dependencies

- Uses: nothing.
- Called by: `ConversationService`.
- Collaborates with: `RunController`, which turns it into an answer.

## 5. Position in Workflow

- Called when: the ID is unknown or belongs to someone else.
- Gets data from: nothing.
- Gives data to: `RunController`.

## 6. Important Notes

- Business rules: both cases look the same to the caller, so an ID cannot be probed.
- Design patterns: none.
- Things to be careful about: it is thrown before anything is saved.

## 7. My Understanding

It is a closed door that does not say who lives behind it.
