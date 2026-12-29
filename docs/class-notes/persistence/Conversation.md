# Conversation

[Back to the index](../README.md)

[Conversation.java](../../../backend/src/main/java/com/claudeduet/persistence/Conversation.java) · JPA entity (package `persistence`)

## 1. Purpose

- Exists to: tie the messages of one chat together.
- Solves: the chat can be shown again after the page or the backend was restarted.

## 2. Responsibilities

1. Hold the owner.
2. Hold the time of the last message, which decides which conversation is the latest.

## 3. Key Methods

| Method | What it does |
|---|---|
| `Conversation(userId)` | A new conversation |
| `messageReceived()` | Sets the time of the last message to now |

### Example

| id | user_id | created_at | last_message_at |
|---|---|---|---|
| c1 | anna | 10:00 | 10:07 |
| c2 | anna | 11:30 | 11:30 |

The latest one is `c2`.

## 4. Dependencies

- Uses: the table `conversation`.
- Called by: `ConversationService`.
- Collaborates with: `Run`, which holds the ID of its conversation.

## 5. Position in Workflow

- Called when: a message arrives.
- Gets data from: `ConversationService`.
- Gives data to: the database.

## 6. Important Notes

- Business rules: runs from before migration V4 belong to no conversation.
- Design patterns: entity.
- Things to be careful about: the messages are not in this table; a `run` is a message with its reply.

## 7. My Understanding

It is the cover of a notebook. The pages are the runs.
