# RunActiveException

[Back to the index](../README.md)

[RunActiveException.java](../../../backend/src/main/java/com/claudeduet/routing/RunActiveException.java) · unchecked exception

## 1. Purpose

- Exists to: say that another request is handling this run.
- Solves: two clicks on the restart icon must not execute a run twice.

## 2. Responsibilities

1. Carry this one fact from `RunService` to the controller.

## 3. Key Methods

| Method | What it does |
|---|---|
| `RunActiveException()` | Has no message, because there is nothing to explain |

### Example

```text
Click 1 → the run goes on
Click 2 → RunActiveException → 409 { "code": "RUN_ACTIVE" }
```

## 4. Dependencies

- Uses: nothing.
- Called by: `RunService`.
- Collaborates with: `RunController`, which turns it into 409.

## 5. Position in Workflow

- Called when: a run is started that is already active.
- Gets data from: `ActiveRuns`.
- Gives data to: `RunController`.

## 6. Important Notes

- Business rules: only one request at a time handles a run.
- Design patterns: exception for an HTTP status.
- Things to be careful about: the page answers a 409 by waiting for the result, not with an error.

## 7. My Understanding

It is the sign "occupied" on the door.
