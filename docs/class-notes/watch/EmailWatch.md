# EmailWatch

[Back to the index](../README.md)

[EmailWatch.java](../../../backend/src/main/java/com/claudeduet/watch/EmailWatch.java) · `@Component`

## 1. Purpose

- Exists to: do one check for new email, from the search to the message.
- Solves: urgent email is in the chat without a question of the user.

## 2. Responsibilities

1. Find new email, without missing one between two checks.
2. Let `EmailPriorities` rank it.
3. Report what is urgent, in one message.
4. Tell the user about failures and about email that was not looked at.

## 3. Key Methods

| Method | What it does |
|---|---|
| `check()` | The whole check; `DONE`, `MORE` (go on at once) or `RETRY` (after a while) |
| `report()` | A notice about a failure outside a check, once |
| `works()` | After this a failure of the same kind is reported again |
| `start()` | Creates the state when there was no check yet |

### Example

```text
signal → search 09:03–now: m7, m8 → rank: m7 HIGH, m8 NORMAL
       → message "Urgent: 1 new email needs you."   m7 DONE
       → m8 WAITING for the hourly message
```

## 4. Dependencies

- Uses: `ToolExecutor` as caller `WATCH`, `EmailPriorities`, `KeptEmails`, `AppMessages`, `Report`, `SkillService`.
- Called by: `SignalListener`, `HourlyUpdate` (failures).
- Collaborates with: `FoundEmailRepository`, `EmailWatchStateRepository`.

## 5. Position in Workflow

- Called when: Gmail gave a signal, after a start, and a minute after a failure.
- Gets data from: Gmail, through the tools.
- Gives data to: `AppMessages`.

## 6. Important Notes

- Business rules: the very first check only remembers its time. A catch-up looks back 24 hours at most and reports only urgent email. At most 20 emails in one message, the rest in the next one.
- Design patterns: fixed workflow with saved steps.
- Things to be careful about: a search returns only the newest 20 emails, so a longer period is halved until each part is complete. Every step must work again after a stop.

## 7. My Understanding

It is a night porter with a notebook: whatever happens, the notebook says where to go on.
