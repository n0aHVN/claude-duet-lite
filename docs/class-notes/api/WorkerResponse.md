# WorkerResponse

[Back to the index](../README.md)

[WorkerResponse.java](../../../backend/src/main/java/com/claudeduet/api/WorkerResponse.java) · package-private `record` (package `api`)

## 1. Purpose

- Exists to: tell the chat page what each helper of a review did.
- Solves: the user sees whether both helpers finished, also after loading the page again.

## 2. Responsibilities

1. Read the trace rows of the workers for all runs of a response with one query.
2. Keep the newest row of each worker, because a continued run can have two.
3. Return numbers and fixed words only.

## 3. Key Methods

| Method | What it does |
|---|---|
| `of()` | The helpers of each run, email first; no entry for a run without helpers |

### Example

```json
[{"name": "EMAIL", "status": "COMPLETED", "reason": null, "read": 12, "findings": 4, "seconds": 9},
 {"name": "CALENDAR", "status": "FAILED", "reason": "OUT_OF_TIME", "read": 0, "findings": 0, "seconds": 60}]
```

## 4. Dependencies

- Uses: `SpanRepository`, `Span`.
- Called by: `RunController`, `ConversationController`.
- Collaborates with: `AuditTrail`, which wrote the rows.

## 5. Position in Workflow

- Called when: a response with runs is built.
- Gets data from: the table `span`.
- Gives data to: the lines below the path in the chat.

## 6. Important Notes

- Business rules: the caller passes only runs of the signed-in user.
- Design patterns: DTO.
- Things to be careful about: no text of an email or event is in these rows, and none may be added.

## 7. My Understanding

It is the time sheet of the two helpers, printed below the answer.
