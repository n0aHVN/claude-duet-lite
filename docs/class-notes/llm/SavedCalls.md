# SavedCalls

[Back to the index](../README.md)

[SavedCalls.java](../../../backend/src/main/java/com/claudeduet/llm/SavedCalls.java) · interface

## 1. Purpose

- Exists to: let a model call ask first whether its answer is already saved.
- Solves: `llm` must not know the package `harness`, but every model call has to pass the saved steps.

## 2. Responsibilities

1. Say what `BudgetedCall` needs from the saved steps.
2. Offer `NONE` for calls whose run is never continued.

## 3. Key Methods

| Method | What it does |
|---|---|
| `next()` | The saved answer, or empty |
| `save()` | Saves a new answer |
| `takeDiscarded()` | Paid answers that no longer fit |
| `scope()` | The steps of one worker, counted on their own |
| `close()` | Nothing more is saved, because nobody waits for that worker |

### Example

```text
next("agent-step") → saved answer   use it; its tokens still count
next("agent-step") → empty          ask the model, then save()
```

## 4. Dependencies

- Uses: `Reply`, `PromptTemplate`.
- Called by: `BudgetedCall`.
- Collaborates with: `StepLog`, which implements it.

## 5. Position in Workflow

- Called when: each model call of a run.
- Gets data from: `run_step`, through `StepLog`.
- Gives data to: `BudgetedCall`.

## 6. Important Notes

- Business rules: a saved answer costs nothing again, but counts for the limits of the run.
- Design patterns: dependency inversion, null object (`NONE`).
- Things to be careful about: the evaluation programs use `NONE`, so they always ask the model.

## 7. My Understanding

It is the question "do we have this already?" in front of every paid call.
