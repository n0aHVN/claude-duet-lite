# RunStep

[Back to the index](../README.md)

[RunStep.java](../../../backend/src/main/java/com/claudeduet/persistence/RunStep.java) · JPA entity, table `run_step`

## 1. Purpose

- Exists to: store one finished step of a run that has not ended.
- Solves: memory is gone after a stop, the database is not.

## 2. Responsibilities

1. Hold an answer of the model, the IDs of a read, or a change.
2. Be unique within its run.

## 3. Key Methods

| Method | What it does |
|---|---|
| `model()` | An answer of the model, with the hash of its prompt |
| `read()` | IDs that were found, or an error code |
| `change()` | Something that the run made; without a result it is only started |

### Example

```text
run_id  step_key              kind    status   result
7f…     agent-step-1          MODEL   DONE     { "content": …, "toolCalls": […], "inputTokens": 812 }
7f…     read-3fa9c0d1e2b45678-1   READ    DONE     { "ids": ["gmail:m1", "gmail:m2"] }
7f…     create-event          CHANGE  STARTED  (empty: look whether it happened)
```

## 4. Dependencies

- Uses: nothing.
- Called by: `StepLog`.
- Collaborates with: `RunStepRepository`.

## 5. Position in Workflow

- Called when: a step has finished, or a change is about to happen.
- Gets data from: `StepLog`.
- Gives data to: `StepLog` of the next execution.

## 6. Important Notes

- Business rules: `MODEL` and `READ` rows are deleted when the run ends; a `CHANGE` row stays, because its key prevents a second draft or event.
- Design patterns: entity with a composite key.
- Things to be careful about: an answer of the model can hold a few words of an email, for example a quote. That is why these rows are deleted at the end.

## 7. My Understanding

One line of the diary: what kind of step, whether it is finished, and the least that is needed to go on.
