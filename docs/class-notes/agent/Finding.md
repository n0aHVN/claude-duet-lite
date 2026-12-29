# Finding

[Back to the index](../README.md)

[Finding.java](../../../backend/src/main/java/com/claudeduet/agent/Finding.java) · record (package `agent`)

## 1. Purpose

- Exists to: hold one statement of a worker with its sources and the words that prove it.
- Solves: the report may use only statements that code can check.

## 2. Responsibilities

1. Hold what the model wrote.
2. Hold a checked finding with its label and the places of its quotes.

## 3. Key Methods

| Method | What it does |
|---|---|
| `Quote` | The label of an email and the words copied from it |
| `Checked` | A finding that passed, with a label such as `E1` |
| `toString()` | Shows no content |

### Example

```json
{ "quotes": [ { "source_label": "S3", "quote": "the Alpha meeting moves to 15:00" } ],
  "statement": "Lan moves the Alpha meeting to 15:00", "source_labels": ["S3"], "uncertain": false }
```

## 4. Dependencies

- Uses: `Passages.Passage`.
- Called by: `Worker`, `FindingCheck`.
- Collaborates with: `WorkerResult`.

## 5. Position in Workflow

- Called when: the model has written its findings.
- Gets data from: the prompt `worker-findings`.
- Gives data to: `FindingCheck`, later the report.

## 6. Important Notes

- Business rules: a finding is untrusted until it is `Checked`.
- Design patterns: value object.
- Things to be careful about: the statement can repeat an instruction from an email. It is only text and must never be used as a command.

## 7. My Understanding

It is a claim with a footnote. Without a footnote that can be looked up it does not count.
