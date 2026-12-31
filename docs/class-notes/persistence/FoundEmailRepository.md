# FoundEmailRepository

[Back to the index](../README.md)

[FoundEmailRepository.java](../../../backend/src/main/java/com/claudeduet/persistence/FoundEmailRepository.java) · repository interface (package `persistence`)

## 1. Purpose

- Exists to: change the list of found emails with single statements.
- Solves: nothing is saved twice, and nothing after a disconnect.

## 2. Responsibilities

1. Add an email once, and only while the state of the user exists.
2. Move entries from one state to the next.
3. Delete old entries and those of a user.

## 3. Key Methods

| Method | What it does |
|---|---|
| `add()` | Returns 1 for a new email and 0 for a known one |
| `findOf()` | Entries in the given states, oldest first |
| `ranked() / notRanked()` | After a ranking; the third failure gives `FAILED` |
| `done()` | Marks entries as reported; returns how many were still open |
| `onlyUrgentFrom()` | At a catch-up: what waited is reported only when it is urgent |
| `deleteDoneBefore() / deleteAllOf()` | Clean up, and for a disconnect |

### Example

```text
add(anna, "18f2a", …) → 1
add(anna, "18f2a", …) → 0   found again by the overlap of two searches
```

## 4. Dependencies

- Uses: `FoundEmail`, SQL of PostgreSQL.
- Called by: `EmailWatch`, `HourlyUpdate`, `Report`, `AppMessages`, `GoogleConnectionService`.
- Collaborates with: `EmailWatchStateRepository`.

## 5. Position in Workflow

- Called when: in every step of a check and of an hourly message.
- Gets data from: `EmailWatch`.
- Gives data to: `EmailWatch`, `HourlyUpdate`.

## 6. Important Notes

- Business rules: `add()` holds the state row (`FOR KEY SHARE`), so a disconnect waits for it and then deletes the entry too.
- Design patterns: repository, idempotent insert (`ON CONFLICT DO NOTHING`).
- Things to be careful about: entities that were read before are old after a statement; read them again.

## 7. My Understanding

It is the list itself, and it does not accept the same line twice.
