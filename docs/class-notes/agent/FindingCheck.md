# FindingCheck

[Back to the index](../README.md)

[FindingCheck.java](../../../backend/src/main/java/com/claudeduet/agent/FindingCheck.java) · final class (package `agent`)

## 1. Purpose

- Exists to: decide which findings of a worker may be used.
- Solves: a model can name a source that it never read, or quote words that nobody wrote.

## 2. Responsibilities

1. Check that each source was read by this worker.
2. Find the quoted words in the text of each opened email.
3. Drop a finding that fails and count why.

## 3. Key Methods

| Method | What it does |
|---|---|
| `check()` | Splits findings into accepted ones with a label, and refused ones by reason |
| `Refusal` | `UNKNOWN_SOURCE`, `QUOTE_NOT_FOUND` |

### Example

```text
S3 was opened: "Hi, the Alpha meeting moves to 15:00. Lan"
{ S3, quote "moves to 15:00" }  → E1
{ S3, quote "moves to 16:00" }  → refused, QUOTE_NOT_FOUND
{ S9 }                          → refused, UNKNOWN_SOURCE
{ S4, only seen as a preview }  → E2, no quote needed
```

## 4. Dependencies

- Uses: `ReadItems`, `Passages`.
- Called by: `Worker`.
- Collaborates with: `Finding`.

## 5. Position in Workflow

- Called when: the findings have the right form.
- Gets data from: the model and `ReadItems`.
- Gives data to: `WorkerResult`.

## 6. Important Notes

- Business rules: one unknown source is enough to drop the whole finding. There is no second try, because a model that is asked again looks for a source that fits.
- Design patterns: filter.
- Things to be careful about: it proves that the words exist, not that they mean what the statement says.

## 7. My Understanding

It is the editor who looks up every footnote and crosses out each sentence whose footnote is wrong.
