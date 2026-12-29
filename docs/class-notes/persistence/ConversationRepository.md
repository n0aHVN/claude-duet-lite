# ConversationRepository

[Back to the index](../README.md)

[ConversationRepository.java](../../../backend/src/main/java/com/claudeduet/persistence/ConversationRepository.java) · Spring Data repository (package `persistence`)

## 1. Purpose

- Exists to: read and save conversations.
- Solves: no hand-written SQL for simple queries.

## 2. Responsibilities

1. Find a conversation of one user.
2. Find the latest one of a user.

## 3. Key Methods

| Method | What it does |
|---|---|
| `findByIdAndUserId()` | Empty when it belongs to someone else |
| `findFirstByUserIdOrderByLastMessageAtDesc()` | The latest one |

### Example

```text
findByIdAndUserId(c1, anna) → c1
findByIdAndUserId(c1, ben)  → empty
```

## 4. Dependencies

- Uses: `Conversation`.
- Called by: `ConversationService`.
- Collaborates with: PostgreSQL.

## 5. Position in Workflow

- Called when: a message arrives or the chat page loads.
- Gets data from: the table `conversation`.
- Gives data to: `ConversationService`.

## 6. Important Notes

- Business rules: every query names the user.
- Design patterns: repository.
- Things to be careful about: do not use `findById` for a request of a user, because it does not check the owner.

## 7. My Understanding

It finds the notebook, but only for its owner.
