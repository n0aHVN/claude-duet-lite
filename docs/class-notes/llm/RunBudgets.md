# RunBudgets

[Back to the index](../README.md)

[RunBudgets.java](../../../backend/src/main/java/com/claudeduet/llm/RunBudgets.java) · `@Component` (package `llm`)

## 1. Purpose

- Exists to: create the budget of a run from the settings.
- Solves: the limits are read in one place, and nobody else has to know them.

## 2. Responsibilities

1. Read the limits from `application.properties`.
2. Start a budget: the time runs from that moment.
3. Offer a budget with the default limits to programs that have no run.

## 3. Key Methods

| Method | What it does |
|---|---|
| `start()` | A new budget for one run |
| `defaults()` | A new budget with the default limits, without Spring |
| `hasRoomForReview()` | Whether 90,000 tokens and 125 seconds would be left for a review |
| `allowReview()` | Gives a run the 100,000 tokens of a review |

### Example

```properties
app.llm.call-retries=3
app.llm.run-retries=4
app.llm.retry-delay=1s
app.llm.run-limit=140s
app.agent.max-steps=20
app.run.max-tokens=50000
app.run.max-cost=0.02
app.agent.max-parallel-reads=2
app.review.max-tokens=100000
```

`start()` at 08:00:00 gives a `RunBudget` that ends at 08:02:20.

## 4. Dependencies

- Uses: the settings of the example.
- Called by: `RunService`; `CheckedCall` for calls without a run.
- Collaborates with: `RunBudget`.

## 5. Position in Workflow

- Called when: a run starts.
- Gets data from: the settings.
- Gives data to: `RunService`, which passes the budget to every step.

## 6. Important Notes

- Business rules: the time limit must be shorter than the 150 seconds that the chat page waits. Only code that has selected a review may call `allowReview()`; the cost limit stays the same.
- Design patterns: factory.
- Things to be careful about: call `start()` once for each run, at its beginning.

## 7. My Understanding

This is the counter where each run gets its wallet. The settings decide how much is in it.
