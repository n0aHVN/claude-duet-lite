# CannotContinueException

[Back to the index](../README.md)

[CannotContinueException.java](../../../backend/src/main/java/com/claudeduet/llm/CannotContinueException.java) · unchecked exception

## 1. Purpose

- Exists to: say that a saved step does not fit this version of the app.
- Solves: an answer to an old prompt must not be used with a new one.

## 2. Responsibilities

1. Stop the run that was to be continued.

## 3. Key Methods

| Method | What it does |
|---|---|
| `CannotContinueException()` | Names the prompt, never its content |

### Example

```text
Before the stop: agent-step v2 was saved with its hash.
The app is updated to agent-step v3 and started.
Continue → other hash → FAILED, CANNOT_CONTINUE: "please send it again"
```

## 4. Dependencies

- Uses: nothing.
- Called by: `StepLog`.
- Collaborates with: `RunService`, which turns it into the end of the run.

## 5. Position in Workflow

- Called when: a continued run reaches a step whose prompt has changed.
- Gets data from: `StepLog`.
- Gives data to: `RunService`.

## 6. Important Notes

- Business rules: the run ends as `FAILED` and is not tried again.
- Design patterns: exception for a rare exit.
- Things to be careful about: only the hash of the prompt is compared. A change of code alone is not noticed.

## 7. My Understanding

The diary was written in an old spelling that the new version cannot read safely, so it is better to start anew.
