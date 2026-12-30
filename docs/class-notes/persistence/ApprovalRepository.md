# ApprovalRepository

[Back to the index](../README.md)

[ApprovalRepository.java](../../../backend/src/main/java/com/claudeduet/persistence/ApprovalRepository.java) · repository interface (package `persistence`)

## 1. Purpose

- Exists to: read approvals and change their state safely.
- Solves: two clicks at the same moment must not both win.

## 2. Responsibilities

1. Find approvals by owner, run or conversation.
2. Change a state only when it is still the expected one.

## 3. Key Methods

| Method | What it does |
|---|---|
| `findByIdAndUserId()` | Only for the owner |
| `findOpenOf()` | Cards of a conversation that wait or are being sent |
| `approve()` | From `WAITING` to `SENDING`, in time only; returns 1 or 0 |
| `change()` | From one state to another; returns 1 or 0 |

### Example

```sql
UPDATE approval SET state = 'SENDING', … WHERE id = ? AND state = 'WAITING' AND expires_at > ?
```

## 4. Dependencies

- Uses: `Approval`.
- Called by: `ApprovalService`, `ToolExecutor`.
- Collaborates with: PostgreSQL.

## 5. Position in Workflow

- Called when: cards are read or decided.
- Gets data from: `ApprovalService`.
- Gives data to: `ApprovalService`: the number of changed rows.

## 6. Important Notes

- Business rules: 0 rows means: somebody else decided first, or the time is over.
- Design patterns: compare-and-set.
- Things to be careful about: never load, check and save instead: between check and save another request can win.

## 7. My Understanding

It is the lock that only one key can turn.
