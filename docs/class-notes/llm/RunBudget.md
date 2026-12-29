# RunBudget

[Back to the index](../README.md)

[RunBudget.java](../../../backend/src/main/java/com/claudeduet/llm/RunBudget.java) · final class (package `llm`)

## 1. Purpose

- Exists to: hold what one run may still use: time, steps, tokens, cost, reads at the same time and extra tries.
- Solves: a run makes several model calls. If each had its own limits, the user could wait far longer than the page does.

## 2. Responsibilities

1. Count the extra tries of the whole run.
2. Know when the run must be over.
3. Say whether another try is allowed, and how long to wait first.
4. Count steps, tokens and cost, and say whether the next model call still fits.
5. Let only two reads run at the same time.
6. Give a worker its own part, a share.

## 3. Key Methods

| Method | What it does |
|---|---|
| `takeRetry()` | Uses up one extra try and returns the wait; empty when no try is allowed |
| `hasTimeFor()` | Whether something that takes at most this long can still end in time |
| `blocks()` | The limit that the next calls would pass, or empty |
| `charge()`, `takeStep()` | Count a model call, and a step of an agent |
| `used()` | Steps, tokens and cost so far, for the trace |
| `inBranch()` | Runs a read as soon as one of the two places is free |
| `share()` | A part for one worker, with its own limits and time; what it uses counts in the whole run too |
| `close()` | Ends a share; true only for the first caller, who then reports how the worker ended |
| `elapsed()`, `startedAfter()` | Time since this budget began, and when a share began within the run |

### Example

Limits: 3 extra tries for a call, 4 for the run, 140 seconds. One attempt takes at most 65 seconds.

| Moment | Call | Result |
|---|---|---|
| Start | `hasTimeFor(65 s)` | `true` |
| Start | `takeRetry(0, 20 s, 65 s)` | wait 20 s, because the provider asked for it |
| Start | `takeRetry(3, null, 65 s)` | empty: this call has used its 3 tries |
| After 90 s | `takeRetry(0, null, 65 s)` | empty: only 50 s are left |
| 48,000 of 50,000 tokens used | `blocks(1, 3,000, true)` | `TOKEN_LIMIT` |
| 20 of 20 steps used | `blocks(1, 100, true)` | `STEP_LIMIT` |

A share of 60,000 tokens in a review of 100,000: the worker stops at 60,000, and also earlier when the whole run is used up.

## 4. Dependencies

- Uses: `Backoff`, a clock.
- Called by: `BudgetedCall`, `AgentLoop`, `Worker`, `WorkerBrief`.
- Collaborates with: `RunBudgets`, which creates it.

## 5. Position in Workflow

- Called when: a model call is about to start, or has just failed.
- Gets data from: `RunBudgets` (limits) and `BudgetedCall` (what failed, what a call cost).
- Gives data to: `BudgetedCall` and `AgentLoop`.

## 6. Important Notes

- Business rules: at most 3 extra tries for one call, 4 for the run, 140 seconds in total. A try starts only if it can end in time, even when it takes its longest time.
- Design patterns: shared budget.
- Things to be careful about: a run that continues keeps its used steps, tokens and cost; only its time starts again. In a share a call only has to start in time, because nobody waits for a late worker; for the whole run it must also end in time. Use one object for the whole run. A new object means a new budget. The correction of an invalid answer is not an extra try, but it needs time.

## 7. My Understanding

This is the wallet of a run. Every extra try is paid from it, and when it is empty the run stops instead of letting the user wait.
