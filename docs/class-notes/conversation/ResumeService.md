# ResumeService

[Back to the index](../README.md)

[ResumeService.java](../../../backend/src/main/java/com/claudeduet/conversation/ResumeService.java) · `@Service`

## 1. Purpose

- Exists to: continue an interrupted run when the user asks for it.
- Solves: after a stop of the backend the question had no answer and had to be typed again.

## 2. Responsibilities

1. Check that the run belongs to the user.
2. Continue it, or return its earlier end.
3. Tell the page which message can be continued.
4. End runs that nobody continued.

## 3. Key Methods

| Method | What it does |
|---|---|
| `resume()` | Continues a run and returns after it has ended |
| `continuable()` | The newest interrupted message, if it is not too old |
| `endOldOnes()` | At the start and once an hour: ends old runs and deletes their steps |

### Example

```text
Open run, last step 5 minutes ago, not handled now   → continues
Open run, being handled now                          → 409 RUN_ACTIVE
Open run, last step 23 hours ago                     → FAILED, INTERRUPTED
Ended run                                            → its earlier reply, nothing runs
Run of another user                                  → 404 RUN_NOT_FOUND
```

## 4. Dependencies

- Uses: `RunService`, `ConversationService`, `ActiveRuns`, `RunStepRepository`, `ProgressFile`.
- Called by: `RunController`, `ConversationController`, the hourly timer.
- Collaborates with: `StepLog`.

## 5. Position in Workflow

- Called when: the user clicks the restart icon, or the page is loaded.
- Gets data from: `run`, `run_step`.
- Gives data to: the chat.

## 6. Important Notes

- Business rules: a run of the email watch cannot be continued; its next check goes on. Nothing continues by itself. The conversation is given as it was when the message was sent. The limits for steps, tokens and cost go on; only the time starts again.
- Design patterns: application service.
- Things to be careful about: it lives in `conversation` and not in `harness`, because it needs the conversation and the run service, and `harness` must not depend on them.

## 7. My Understanding

It is the one who picks up a dropped call, but only when the user presses redial.
