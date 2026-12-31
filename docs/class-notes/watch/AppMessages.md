# AppMessages

[Back to the index](../README.md)

[AppMessages.java](../../../backend/src/main/java/com/claudeduet/watch/AppMessages.java) · `@Component`

## 1. Purpose

- Exists to: create the runs of the watch, and turn them into chat messages.
- Solves: message, sources and the state of the emails are saved together or not at all.

## 2. Responsibilities

1. Start a run with a key instead of a request.
2. End it with a message, quietly, or delete it when nothing was found.
3. Put the message into the latest conversation.
4. Let only one job of the watch work at a time.

## 3. Key Methods

| Method | What it does |
|---|---|
| `alone()` | The lock for checks and hourly messages |
| `start() / startOnce()` | A run; the second only when this due time had none |
| `say()` | The message, its sources and its emails in one transaction |
| `end() / discard()` | An end without a message; no trace of an empty check |
| `text()` | The language that the user typed last |

### Example

```text
schedule_key = email-check:2026-12-30T02:05:00Z
schedule_key = email-digest:2026-12-30T12:00     a second one for this hour is refused
```

## 4. Dependencies

- Uses: `RunRepository`, `ConversationRepository`, `EvidenceRepository`, `EvidencePassageRepository`, `RouteDecisionRepository`.
- Called by: `EmailWatch`, `HourlyUpdate`.
- Collaborates with: `Run.ofWatch()`, `WatchText`.

## 5. Position in Workflow

- Called when: a check or an hourly message starts and ends.
- Gets data from: `EmailWatch`, `HourlyUpdate`.
- Gives data to: the chat page, through the table `run`.

## 6. Important Notes

- Business rules: nothing is said after a disconnect, or when no email of the message is open any more.
- Design patterns: unit of work, idempotency key.
- Things to be careful about: `say()` returns false when nothing was saved; the caller must then end the run.

## 7. My Understanding

It is the only pen that may write in the chat without a question.
