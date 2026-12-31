# HourlyUpdate

[Back to the index](../README.md)

[HourlyUpdate.java](../../../backend/src/main/java/com/claudeduet/watch/HourlyUpdate.java) · `@Component`

## 1. Purpose

- Exists to: write one message an hour about the new emails that are not urgent.
- Solves: the user knows what came without being disturbed for each email.

## 2. Responsibilities

1. Collect what waits: normal, low, and not classified.
2. Let `UpdateWriter` write about the first 20.
3. Save one message, or none when nothing waits.

## 3. Key Methods

| Method | What it does |
|---|---|
| `update()` | The whole message for one due time |

### Example

```text
3 new emails since the last update.
- Ben, "Slides": Ben asks you to look at his slides by next week. [1]
Low priority
- Forum, "3 new answers": There are new answers in a topic that you follow. [2]
Not classified
- Thu, "Notes" [3]
```

## 4. Dependencies

- Uses: `AppMessages`, `UpdateWriter`, `Report`, `KeptEmails`, `RunBudgets`.
- Called by: `UpdateTimer`.
- Collaborates with: `EmailWatch`, which reports the urgent ones and the failures.

## 5. Position in Workflow

- Called when: every full hour.
- Gets data from: the list and the kept priorities.
- Gives data to: `AppMessages`.

## 6. Important Notes

- Business rules: at most 100 emails. When the model fails, the message is only a list and the run is `PARTIAL`. When Gmail fails, the emails wait for the next hour.
- Design patterns: fixed workflow.
- Things to be careful about: nothing is written while a catch-up is due, because it decides which emails still count.

## 7. My Understanding

It is the hourly mail round: everything that could wait comes together.
