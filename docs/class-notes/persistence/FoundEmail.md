# FoundEmail

[Back to the index](../README.md)

[FoundEmail.java](../../../backend/src/main/java/com/claudeduet/persistence/FoundEmail.java) · `@Entity`, table `email_triage`

## 1. Purpose

- Exists to: remember one email that the watch has found and what became of it.
- Solves: every email is reported once, also when the app stops in between.

## 2. Responsibilities

1. Name the email by its Gmail ID, without sender, subject or text.
2. Hold its state, the number of failed rankings and the message that reported it.
3. Say whether only an urgent one counts, because a catch-up found it.

## 3. Key Methods

| Method | What it does |
|---|---|
| `getStatus()` | `NEW`, `WAITING`, `FAILED` or `DONE` |
| `isUrgentOnly()` | Found by a catch-up: no hourly message about it |
| `getGmailMessageId()` | Key of the email in Gmail and in the table `email` |

### Example

```text
NEW      found, not ranked yet
WAITING  ranked, not reported yet
FAILED   three rankings failed, will be listed without a priority
DONE     reported, gone, or not worth a message after a catch-up
```

## 4. Dependencies

- Uses: JPA.
- Called by: `EmailWatch`, `HourlyUpdate`, `Report`.
- Collaborates with: `KeptEmail`, which holds content and priority, encrypted.

## 5. Position in Workflow

- Called when: a search finds a new email, and in each later step.
- Gets data from: `FoundEmailRepository`.
- Gives data to: `EmailWatch`, `HourlyUpdate`.

## 6. Important Notes

- Business rules: after three failed rankings the email is not ranked any more. Done entries are deleted after a day.
- Design patterns: entity as a to-do entry (outbox).
- Things to be careful about: the priority is not here. When the kept email is gone, the watch ranks it again.

## 7. My Understanding

It is one line of a to-do list, with a number instead of a name.
