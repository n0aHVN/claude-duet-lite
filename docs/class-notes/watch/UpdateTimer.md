# UpdateTimer

[Back to the index](../README.md)

[UpdateTimer.java](../../../backend/src/main/java/com/claudeduet/watch/UpdateTimer.java) · `@Component`, only when `app.watch.enabled` is true

## 1. Purpose

- Exists to: start the hourly message.
- Solves: Spring needs one method that belongs to the clock.

## 2. Responsibilities

1. Run at every full hour in the time zone of the user.
2. Find the connected user.
3. Pass on the due minute as the key of this hour.

## 3. Key Methods

| Method | What it does |
|---|---|
| `due()` | Called by Spring by `app.watch.update-cron` |

### Example

```text
0 0 * * * *   at minute 0 of every hour
```

## 4. Dependencies

- Uses: `HourlyUpdate`, `SignalListener.isCatchUpDue()`, `GoogleConnectionService`.
- Called by: the scheduler of Spring.
- Collaborates with: `HourlyUpdate`.

## 5. Position in Workflow

- Called when: every full hour while the app runs.
- Gets data from: the clock.
- Gives data to: `HourlyUpdate`.

## 6. Important Notes

- Business rules: nothing happens without a usable Google connection.
- Design patterns: scheduled task.
- Things to be careful about: an hour that passed while the app was off is not made up for.

## 7. My Understanding

It is the clock on the wall.
