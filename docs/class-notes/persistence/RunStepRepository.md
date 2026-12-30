# RunStepRepository

[Back to the index](../README.md)

[RunStepRepository.java](../../../backend/src/main/java/com/claudeduet/persistence/RunStepRepository.java) · Spring Data repository

## 1. Purpose

- Exists to: read, save and delete the steps of runs.
- Solves: deleting has rules, and they should stand in one place.

## 2. Responsibilities

1. Find the steps of a run and the time of the last one.
2. Delete the progress, but never the record of a change.

## 3. Key Methods

| Method | What it does |
|---|---|
| `findByKeyRunId()` | All steps of a run |
| `startChange()` | Saves the key of a sending before it is made; 0 means it was there already |
| `lastOf()` | When the last step finished |
| `deleteSteps()` | Deletes saved steps that no longer fit |
| `deleteProgressOf()` | At the end of a run |
| `deleteProgressOfUser()` | When Google is disconnected |
| `deleteProgressOfEnded()` | Rows that a late read saved after its run had ended |

### Example

```text
A run with agent-step-1 (MODEL), read-…-1 (READ) and create-event (CHANGE) ends:
deleteProgressOf(run) → only create-event is left
```

## 4. Dependencies

- Uses: `RunStep`, `Run`.
- Called by: `StepLog`, `ToolExecutor`, `RunService`, `ResumeService`, `GoogleConnectionService`, `ProgressFile`.
- Collaborates with: PostgreSQL.

## 5. Position in Workflow

- Called when: a step is saved, a run ends, or the user disconnects.
- Gets data from: `run_step`.
- Gives data to: its callers.

## 6. Important Notes

- Business rules: a `CHANGE` row is deleted only together with its run.
- Design patterns: repository.
- Things to be careful about: each delete says `kind <> CHANGE`. A new delete needs the same condition.

## 7. My Understanding

It is the archive clerk who shreds the notes at the end of the day but never a receipt.
