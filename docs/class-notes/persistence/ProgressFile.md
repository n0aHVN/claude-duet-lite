# ProgressFile

[Back to the index](../README.md)

[ProgressFile.java](../../../backend/src/main/java/com/claudeduet/persistence/ProgressFile.java) · `@Component`

## 1. Purpose

- Exists to: write the plan and progress of each open agent run to a file.
- Solves: the roadmap asks for progress that a new context can continue from without the whole history (G4.2).

## 2. Responsibilities

1. Write the file after each step.
2. Name the next open step.
3. Delete the file when the run ends.

## 3. Key Methods

| Method | What it does |
|---|---|
| `write()` | Writes a draft first and then moves it, so that no half file is left |
| `read()` | Reads it, or empty |
| `Progress.nextStep()` | The first step that is still open |
| `keepOnly()` | Deletes the files of runs that have ended |

### Example

```text
var/progress/7f….json
{ "runId": "7f…", "status": "RUNNING",
  "plan": [ { "id": 1, "action": "SEARCH_EMAIL", "doneWhen": "ITEM_FOUND",   "status": "DONE" },
            { "id": 2, "action": "OPEN_EMAIL",   "doneWhen": "EMAIL_OPENED", "status": "OPEN" } ],
  "items": { "S1": "gmail:m1" }, "usedSteps": 2, "usedTokens": 3100, "lastStep": "read-3fa9c0d1e2b45678-1" }
```

## 4. Dependencies

- Uses: `RunStepRepository`, the setting `app.agent.progress-dir`.
- Called by: `AgentLoop`, `RunService`, `ResumeService`, `GoogleConnectionService`.
- Collaborates with: `Planner`.

## 5. Position in Workflow

- Called when: a step of the agent has ended.
- Gets data from: the plan, `ReadItems`, the budget.
- Gives data to: a person or a new context.

## 6. Important Notes

- Business rules: states, labels and IDs only: no question, search words, sender, subject or text.
- Design patterns: progress file.
- Things to be careful about: the app itself continues from `run_step`, not from this file. So a file that cannot be written is only a warning in the log.

## 7. My Understanding

It is the sticky note on the folder: what is done, what is next, and no secrets on it.
