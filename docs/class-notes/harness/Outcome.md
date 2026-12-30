# Outcome

[Back to the index](../README.md)

[Outcome.java](../../../backend/src/main/java/com/claudeduet/harness/Outcome.java) · record (package `harness`)

## 1. Purpose

- Exists to: be the one result type of every path.
- Solves: `RunService` ends a run in the same way, whoever did the work.

## 2. Responsibilities

1. Hold status, reason, reply, the evidence to save and the places of the proven words in it.
2. Hold the names of the reasons that several paths share.

## 3. Key Methods

| Method | What it does |
|---|---|
| `Outcome(status, stopReason, reply)` | A result without sources |
| `evidence()` | The rows to save with the run |
| `draft()` | An email, or events, that becomes a card when the run ends, otherwise null |
| `passages()` | Where in the opened emails the words are that prove the answer |

### Example

| Path | status | stopReason | evidence |
|---|---|---|---|
| Latest email, answered | `COMPLETED` | `ANSWERED` | 1 row |
| No match | `COMPLETED` | `NOT_FOUND` | none |
| Gmail did not answer | `FAILED` | `RETRIEVAL_FAILED` | none |
| The agent used all its steps | `LIMIT_REACHED` | `STEP_LIMIT` | what it found so far |
| One helper of a review failed | `PARTIAL` | `WORKER_FAILED` | what the other one found |
| An action needs approval | `WAITING_APPROVAL` | `APPROVAL_REQUIRED` | none |
| The email announces no meeting | `COMPLETED` | `NO_EVENT` | the email |

## 4. Dependencies

- Uses: `Proposal`, `Run.Status`, `Evidence`, `EvidencePassage`.
- Called by: `DirectLookup`, `ContextAnswer`, `AgentLoop`, `BriefWorkflow`, `ReplyWorkflow`, `ReviewOrchestrator`.
- Collaborates with: `RunService`, which saves it.

## 5. Position in Workflow

- Called when: a path has finished.
- Gets data from: the path.
- Gives data to: `RunService`.

## 6. Important Notes

- Business rules: only a reply that names sources has evidence.
- Design patterns: value object.
- Things to be careful about: the reply can hold private text, so `toString()` leaves it out.

## 7. My Understanding

It is the form that every worker fills in at the end.
