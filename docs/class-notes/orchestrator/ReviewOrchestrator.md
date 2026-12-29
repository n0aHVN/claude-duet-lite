# ReviewOrchestrator

[Back to the index](../README.md)

[ReviewOrchestrator.java](../../../backend/src/main/java/com/claudeduet/orchestrator/ReviewOrchestrator.java) · `@Component` (package `orchestrator`)

## 1. Purpose

- Exists to: do a whole review, from the request to the report, with an Email Worker and a Calendar Worker that work at the same time.
- Solves: one slow or failed worker must not hold up or spoil the result of the other one.

## 2. Responsibilities

1. Get topic and days from `ScopeReader`; without them the run ends as `STAGE_FAILED`.
2. Give each worker its share of the budget and start both.
3. Wait for each one no longer than its brief allows.
4. Close the share of a late worker, so that its answer is ignored and not saved.
5. Let `FindingPairs` compare the findings, only when both workers finished and found something.
6. Choose status and reason, and return the report with its sources and proven words.
7. Pass on what ends the whole run, such as an app that is stopping.

## 3. Key Methods

| Method | What it does |
|---|---|
| `run()` | The whole review |
| `outcome()` | Status and reason, the worst one first |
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

- Uses: `ScopeReader`, `Worker`, `WorkerBrief`, `FindingPairs`, `ReviewText`, `AuditTrail`, `RunBudget`.
- Called by: `RunService`.
- Collaborates with: `WorkerResult`.

## 5. Position in Workflow

- Called when: `PolicyEngine` selected `MULTI_AGENT`.
- Gets data from: the run, the earlier exchanges and the budget.
- Gives data to: `RunService`, as an `Outcome`.

## 6. Important Notes

- Business rules: exactly two workers, one level deep. It is code, so no model decides who works or how long.
- Reasons, in this order: `WORKER_FAILED`, `WORKER_LIMIT`, `NOT_COMPARED`, `NOT_FOUND`, `ANSWERED`. Only the last two are `COMPLETED`.
- Design patterns: orchestrator with fixed workers, fan-out and fan-in.
- Things to be careful about: a worker that is late may finish in the same moment. Whoever closes the share first decides which result counts.

## 7. My Understanding

It is a team leader with two helpers and a stopwatch: both start together, and whoever is not back in time is left out of the report.
