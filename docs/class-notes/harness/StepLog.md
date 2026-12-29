# StepLog

[Back to the index](../README.md)

[StepLog.java](../../../backend/src/main/java/com/claudeduet/harness/StepLog.java) · class, one object for each execution of a run

## 1. Purpose

- Exists to: remember the finished steps of one run, so that an interrupted run can continue.
- Solves: without it, a stopped run would ask and pay the model for everything again.

## 2. Responsibilities

1. Give back a saved answer of the model instead of a new call.
2. Do a read again and keep only what it found the first time.
3. Drop the later saved answers when a read finds something else.
4. Make a change, such as a new event, only once.
5. Keep the steps of two workers apart, so that they can run in any order.

## 3. Key Methods

| Method | What it does |
|---|---|
| `next()` | The saved answer for the next call with this prompt, or empty |
| `save()` | Saves a new answer of the model |
| `read()` | Does the read and compares it with the saved IDs |
| `takeDiscarded()` | Answers that no longer fit; they were paid, so they still count |
| `change()` | Saves the key first, then makes the change |
| `scope()` | The steps of one worker |

### Example

```text
Saved before the stop:          After "Continue":
agent-plan-1   the plan         taken from the table, no call
agent-step-1   search "shop"    taken from the table, no call
read-ab12…-1   IDs [m1, m2]     Gmail is asked again, reduced to m1 and m2
(stopped here)                  agent-step-2: the model is asked

If m2 is gone now: m1 is what is left, so every saved step after this read is dropped.

With workers:   email:worker-step-1, email:read-cd34…-1, calendar:worker-step-1
If a read of the Email Worker changed, its later steps and those of the run itself are dropped.
The steps of the Calendar Worker stay.
```

## 4. Dependencies

- Uses: `RunStepRepository`, `Reply`, `ToolResult`, `PromptTemplate`.
- Called by: `BudgetedCall` through `SavedCalls`, and `ActiveRuns` for reads.
- Collaborates with: `ActiveRuns`, `ResumeService`.

## 5. Position in Workflow

- Called when: a run calls the model or reads.
- Gets data from: `run_step`.
- Gives data to: `run_step` and the run itself.

## 6. Important Notes

- Business rules: a run that continues is executed again from its start. A read never saves its content, only IDs or an error code. Nothing uses `change()` in the app yet; drafts (CDL-24) and events (CDL-29) will.
- Design patterns: event replay, idempotency key.
- Things to be careful about: a model answer can hold words of an email, such as a quote; it is deleted when the run ends. Another version of a prompt stops the run with `CannotContinueException`.

## 7. My Understanding

It is the diary of a run. After a crash the run reads its own diary up to the last line and goes on writing.
