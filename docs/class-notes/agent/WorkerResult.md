# WorkerResult

[Back to the index](../README.md)

[WorkerResult.java](../../../backend/src/main/java/com/claudeduet/agent/WorkerResult.java) · record (package `agent`)

## 1. Purpose

- Exists to: say what one worker found, what is missing and what it used.
- Solves: the report must be able to say honestly what it does not know.

## 2. Responsibilities

1. Hold status and reason.
2. Hold the checked findings and the items that they point to.
3. Name the gaps, such as a day with more emails than were read.
4. Count what was read, opened, accepted, refused and used.

## 3. Key Methods

| Method | What it does |
|---|---|
| `Status` | `COMPLETED`, `LIMIT_REACHED` (with findings), `FAILED` |
| `Reason` | Why it is not completed |
| `Gap` | One thing that was not read, as a fixed word and a day |

### Example

```text
WorkerResult[LIMIT_REACHED, TOKEN_LIMIT, 4 findings]
gaps:   MORE_THAT_DAY 28/12, DAY_NOT_READ 23/12
counts: read 47, opened 6, accepted 4, refused { QUOTE_NOT_FOUND=1 }
```

## 4. Dependencies

- Uses: `Finding`, `ReadItems`.
- Called by: `Worker`.
- Collaborates with: `ReviewOrchestrator`.

## 5. Position in Workflow

- Called when: a worker ends, also when it failed.
- Gets data from: `Worker`.
- Gives data to: the report and the audit trail.

## 6. Important Notes

- Business rules: `EVENTS_LEFT_OUT` is set in a review without a topic when an event that was read has no finding. Nothing found is `COMPLETED`. All findings refused is `FAILED` with `NO_EVIDENCE`. A limit without any finding is `FAILED`.
- Design patterns: result object.
- Things to be careful about: gaps are fixed words, not sentences, because the report is written in the language of the user.

## 7. My Understanding

It is the job sheet handed back: what was done, what was left out, and why.
