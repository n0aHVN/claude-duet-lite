# ActiveRuns

[Back to the index](../README.md)

[ActiveRuns.java](../../../backend/src/main/java/com/claudeduet/harness/ActiveRuns.java) · `@Component`

## 1. Purpose

- Exists to: know which runs this process is handling right now.
- Solves: an open run in the database can be working or interrupted, and the row looks the same.

## 2. Responsibilities

1. Let only one request handle a run.
2. Keep the `StepLog` of each run.
3. Send each read of a run through its `StepLog`.

## 3. Key Methods

| Method | What it does |
|---|---|
| `start()` | Gives the `StepLog`, or empty when somebody is handling the run |
| `end()` | The run is not handled any more |
| `isActive()` | Whether this process is handling the run |
| `read()` | Does a read with the `StepLog` of the run, in the scope of the worker that asks |

### Example

```text
The user clicks "Continue" twice:
first click   start(run) → StepLog   the run goes on
second click  start(run) → empty     409 RUN_ACTIVE
```

## 4. Dependencies

- Uses: `RunStepRepository`, `StepLog`.
- Called by: `RunService`, `ResumeService`, `ToolExecutor` through `SavedReads`.
- Collaborates with: `ConversationController`, which shows the icon only for a run that is not active.

## 5. Position in Workflow

- Called when: a run starts, reads or ends.
- Gets data from: memory only.
- Gives data to: `RunService`, `ToolExecutor`.

## 6. Important Notes

- Business rules: an open run that is not here was interrupted.
- Design patterns: registry.
- Things to be careful about: the list is in memory, so it works for one backend process only. `end()` must always follow `start()`, also after an error.

## 7. My Understanding

It is the board at the door that says who is working on what. After a restart the board is empty, and exactly that shows which work was left lying.
