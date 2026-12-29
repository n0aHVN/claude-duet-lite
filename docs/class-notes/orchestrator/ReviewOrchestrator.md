# ReviewOrchestrator

[Back to the index](../README.md)

[ReviewOrchestrator.java](../../../backend/src/main/java/com/claudeduet/orchestrator/ReviewOrchestrator.java) · `@Component` (package `orchestrator`)

## 1. Purpose

- Exists to: let the Email Worker and the Calendar Worker do their tasks at the same time.
- Solves: one slow or failed worker must not hold up or spoil the result of the other one.

## 2. Responsibilities

1. Give each worker its share of the budget and start both.
2. Wait for each one no longer than its brief allows.
3. Close the share of a late worker, so that its answer is ignored and not saved.
4. Pass on what ends the whole run, such as an app that is stopping.

The scope of a review, the comparison and the report come with CDL-23.

## 3. Key Methods

| Method | What it does |
|---|---|
| `runWorkers()` | Runs both briefs and returns both results |
| `await()` | One result, or `OUT_OF_TIME` when the worker is late |

### Example

```text
 0 s   email share 60,000 tokens, calendar share 20,000 tokens, both start
 5 s   calendar: COMPLETED, 3 findings
60 s   email is still waiting for the model → share closed, FAILED, OUT_OF_TIME
result emails FAILED, events COMPLETED
70 s   the email answer arrives → ignored, not saved
```

## 4. Dependencies

- Uses: `Worker`, `WorkerBrief`, `RunBudget`.
- Called by: tests; `RunService` from CDL-23.
- Collaborates with: `WorkerResult`.

## 5. Position in Workflow

- Called when: a review has its two briefs.
- Gets data from: the briefs and the budget of the run.
- Gives data to: the report (CDL-23).

## 6. Important Notes

- Business rules: exactly two workers, one level deep. It is code, so no model decides who works or how long.
- Design patterns: orchestrator with fixed workers, fan-out and fan-in.
- Things to be careful about: a worker that is late may finish in the same moment. Whoever closes the share first decides which result counts.

## 7. My Understanding

It is a team leader with two helpers and a stopwatch: both start together, and whoever is not back in time is left out of the report.
