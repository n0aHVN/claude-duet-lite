# ContextAnswer

[Back to the index](../README.md)

[ContextAnswer.java](../../../backend/src/main/java/com/claudeduet/grounding/ContextAnswer.java) · Spring component (package `grounding`)

## 1. Purpose

- Exists to: answer from emails and events that the conversation already knows.
- Solves: "Who sent it?" needs no new read of Gmail.

## 2. Responsibilities

1. Turn the saved details into entries.
2. Let `EntryAnswerer` answer from them.
3. Give nothing back when the details are not enough.

## 3. Key Methods

| Method | What it does |
|---|---|
| `run()` | The outcome, or empty when the saved details do not answer the request |

### Example

```text
items    S1 = email from Lan, "Budget"
request  "Who sent it?"
→ Lan sent it.
  evidence: the row of S1, which keeps its old time of reading, so the page shows "(read 2026-12-25 16:00)"

request  "What is the amount in it?"   → empty: the text was never saved, so the agent has to open the email
```

## 4. Dependencies

- Uses: `EntryAnswerer`, `FoundEntries`, `UserClock`, `CompletionCheck`.
- Called by: `RunService`.
- Collaborates with: `PolicyEngine`, which chose this path.

## 5. Position in Workflow

- Called when: the path is `ANSWER_FROM_CONTEXT`.
- Gets data from: the known items of the conversation.
- Gives data to: `RunService`, as an `Outcome`.

## 6. Important Notes

- Business rules: the source line shows when the item was read, because it can have changed since. The new evidence keeps that time.
- Design patterns: strategy for one path.
- Things to be careful about: it must never be used for a question about the present state; `PolicyEngine` checks that.

## 7. My Understanding

It answers from the notes on the desk instead of walking to the archive again.
