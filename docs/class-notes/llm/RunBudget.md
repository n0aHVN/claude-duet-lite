# RunBudget

[Back to the index](../README.md)

[RunBudget.java](../../../backend/src/main/java/com/claudeduet/llm/RunBudget.java) · final class (package `llm`)

## 1. Purpose

- Exists to: hold what one run may still use: extra tries and time.
- Solves: a run makes several model calls. If each had its own limits, the user could wait far longer than the page does.

## 2. Responsibilities

1. Count the extra tries of the whole run.
2. Know when the run must be over.
3. Say whether another try is allowed, and how long to wait first.

## 3. Key Methods

| Method | What it does |
|---|---|
| `takeRetry()` | Uses up one extra try and returns the wait; empty when no try is allowed |
| `hasTimeFor()` | Whether something that takes at most this long can still end in time |

### Example

Limits: 3 extra tries for a call, 4 for the run, 140 seconds. One attempt takes at most 65 seconds.

| Moment | Call | Result |
|---|---|---|
| Start | `hasTimeFor(65 s)` | `true` |
| Start | `takeRetry(0, 20 s, 65 s)` | wait 20 s, because the provider asked for it |
| Start | `takeRetry(3, null, 65 s)` | empty: this call has used its 3 tries |
| After 90 s | `takeRetry(0, null, 65 s)` | empty: only 50 s are left |

## 4. Dependencies

- Uses: `Backoff`, a clock.
- Called by: `CheckedCall`.
- Collaborates with: `RunBudgets`, which creates it.

## 5. Position in Workflow

- Called when: a model call is about to start, or has just failed.
- Gets data from: `RunBudgets` (limits) and `CheckedCall` (what failed, how long an attempt can take).
- Gives data to: `CheckedCall`.

## 6. Important Notes

- Business rules: at most 3 extra tries for one call, 4 for the run, 140 seconds in total. A try starts only if it can end in time, even when it takes its longest time.
- Design patterns: shared budget.
- Things to be careful about: use one object for the whole run. A new object means a new budget. The correction of an invalid answer is not an extra try, but it needs time.

## 7. My Understanding

This is the wallet of a run. Every extra try is paid from it, and when it is empty the run stops instead of letting the user wait.
