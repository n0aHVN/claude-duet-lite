# SignalListener

[Back to the index](../README.md)

[SignalListener.java](../../../backend/src/main/java/com/claudeduet/watch/SignalListener.java) · `@Component`, only when `app.watch.enabled` is true

## 1. Purpose

- Exists to: wait for the signals of Gmail in its own thread, and start the checks.
- Solves: somebody has to listen while no user asks anything.

## 2. Responsibilities

1. Wait for signals and start one check for several of them.
2. Start with a catch-up when the app has not listened for 15 minutes.
3. Register the mailbox at the start, after a new sign-in and once a day.
4. Report a lasting failure of the signals.

## 3. Key Methods

| Method | What it does |
|---|---|
| `start() / stop()` | The thread, with the app |
| `turn()` | One round; returns how long to wait before the next |
| `isCatchUpDue()` | Whether the app was off or asleep and has not caught up yet |

### Example

| Round | Situation | What it does |
|---|---|---|
| 1 | App just started | Catch-up, register, wait |
| 2 | No signal for a minute | Nothing |
| 3 | Two signals | One check |
| 4 | Computer slept for 3 hours | Catch-up |

## 4. Dependencies

- Uses: `GmailSignals`, `EmailWatch`, `GoogleConnectionService`, `Backoff`.
- Called by: Spring, when the app is ready.
- Collaborates with: `UpdateTimer`, which asks `isCatchUpDue()`.

## 5. Position in Workflow

- Called when: all the time while the app runs.
- Gets data from: `GmailSignals`.
- Gives data to: `EmailWatch`.

## 6. Important Notes

- Business rules: without signals there is no check (decision of the owner). A quiet inbox is not a reason for a catch-up.
- Design patterns: event loop.
- Things to be careful about: an exception must never end the thread. Tests call `turn()` with their own clock and never start the thread.

## 7. My Understanding

It is the ear of the watch.
