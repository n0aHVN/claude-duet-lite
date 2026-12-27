# CompletionCheck

[Back to the index](../README.md)

[CompletionCheck.java](../../../backend/src/main/java/com/claudeduet/grounding/CompletionCheck.java) · final class (package `grounding`)

## 1. Purpose

- Exists to: decide what a finished path is worth.
- Solves: a model can say that it is done without any proof, so its word alone must never end a run as `COMPLETED`.

## 2. Responsibilities

1. Compare what the model claims with what code has really read.
2. Choose status and stop reason, the same way for every path.

## 3. Key Methods

| Method | What it does |
|---|---|
| `decide()` | Returns the `Verdict`: status and stop reason |
| `Claim` | What the model says: `ANSWERED`, `PARTIAL`, `NOT_FOUND`, or `NONE` when it gave no usable answer |
| `Found` | What code knows: number of reads, sources that were read, sources that are missing, proven sources, cut emails |

### Example

| The model claims | Code has found | Verdict |
|---|---|---|
| `ANSWERED` | 1 read, 1 proven source | `COMPLETED`, `ANSWERED` |
| `ANSWERED` | 1 read, no proven source | `FAILED`, `INSUFFICIENT_EVIDENCE` |
| `ANSWERED` | Gmail read, Calendar failed | `PARTIAL`, `SOURCE_MISSING` |
| `NOT_FOUND` | nothing was read | `FAILED`, `NO_DECISION` |
| `NOT_FOUND` | an opened email was cut | `PARTIAL`, `SOURCE_CUT` |

## 4. Dependencies

- Uses: `Run.Status`, `Outcome` (names of the reasons), `SourceType`.
- Called by: `AgentLoop`, `DirectLookup`, `ContextAnswer`.
- Collaborates with: `EntryAnswerer` and `ReadItems`, which know the proven sources.

## 5. Position in Workflow

- Called when: the reads are over and the model has answered.
- Gets data from: the path that did the work.
- Gives data to: the same path, which writes the reply for this verdict.

## 6. Important Notes

- Business rules: the model can only lower the result. `PARTIAL` stays `PARTIAL`, also when every source was read.
- Design patterns: policy as a pure function, so each row can be tested without a model.
- Things to be careful about: the order of the rules matters. A failed read comes before everything else. Limits and hand-overs do not come here, because nothing claims to be complete there.

## 7. My Understanding

It is the teacher who marks the work. The student may write "finished", but the mark depends on what is on the paper.
