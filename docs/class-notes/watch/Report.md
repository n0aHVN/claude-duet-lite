# Report

[Back to the index](../README.md)

[Report.java](../../../backend/src/main/java/com/claudeduet/watch/Report.java) · final class (package `watch`)

## 1. Purpose

- Exists to: collect the emails of one message with their sources.
- Solves: an email that was deleted in the meantime is not reported.

## 2. Responsibilities

1. Ask Gmail for each email.
2. Make the line, the source and the passage behind it.
3. Remember which entries of the list belong to the message.

## 3. Key Methods

| Method | What it does |
|---|---|
| `add()` | Adds one email; null when it is gone |
| `read()` | Opens an email as the caller `WATCH` |
| `GmailFailed` | Ends the work when Gmail does not say whether an email exists |

### Example

```text
add(m7) → line [1], evidence 1
add(m8) → null, m8 was deleted: entry DONE, no line
add(m9) → line [2], evidence 2
```

## 4. Dependencies

- Uses: `ToolExecutor`, `FoundEntries`, `FoundEmailRepository`.
- Called by: `EmailWatch`, `HourlyUpdate`.
- Collaborates with: `WatchText.Line`.

## 5. Position in Workflow

- Called when: just before a message is written.
- Gets data from: Gmail.
- Gives data to: `WatchText`, `AppMessages`.

## 6. Important Notes

- Business rules: numbers of lines and sources are always the same.
- Design patterns: collecting parameter.
- Things to be careful about: start a new one when Gmail fails in the middle, or half of the emails are reported.

## 7. My Understanding

It checks every name on the list once more before the letter goes out.
