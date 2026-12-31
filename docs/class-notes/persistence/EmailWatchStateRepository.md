# EmailWatchStateRepository

[Back to the index](../README.md)

[EmailWatchStateRepository.java](../../../backend/src/main/java/com/claudeduet/persistence/EmailWatchStateRepository.java) · repository interface (package `persistence`)

## 1. Purpose

- Exists to: read and change the state of the watch with single statements.
- Solves: a check that is still running cannot bring back what a disconnect deleted.

## 2. Responsibilities

1. Create the state once.
2. Move the search time forward, never back.
3. Remember and forget the last reported failure.
4. Let a disconnect wait until a message is saved.

## 3. Key Methods

| Method | What it does |
|---|---|
| `start()` | Inserts the row, or does nothing when it is there |
| `lock()` | Holds the row until the transaction ends; empty after a disconnect |
| `setCheckedUntil()` | Only forward |
| `setLastErrorCode() / clearErrorCode()` | Failure that the user knows about; cleared only when it is one of the given ones |
| `deleteAllOf()` | For a disconnect |

### Example

```sql
UPDATE email_watch SET checked_until = ? WHERE user_id = ? AND checked_until < ?
```

## 4. Dependencies

- Uses: `EmailWatchState`.
- Called by: `EmailWatch`, `AppMessages`, `GoogleConnectionService`.
- Collaborates with: PostgreSQL.

## 5. Position in Workflow

- Called when: during a check, when a message is saved, and at a disconnect.
- Gets data from: `EmailWatch`.
- Gives data to: `EmailWatch`.

## 6. Important Notes

- Business rules: without this row nothing is found, reported or noticed.
- Design patterns: repository, compare-and-set.
- Things to be careful about: `lock()` works only inside a transaction.

## 7. My Understanding

Its row is the switch: when it is gone, a running check can finish but changes nothing.
