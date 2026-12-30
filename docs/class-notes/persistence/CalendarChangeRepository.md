# CalendarChangeRepository

[Back to the index](../README.md)

[CalendarChangeRepository.java](../../../backend/src/main/java/com/claudeduet/persistence/CalendarChangeRepository.java) · `JpaRepository` (package `persistence`)

## 1. Purpose

- Exists to: read the events of cards and change their state safely.
- Solves: two clicks at the same time must not create an event twice.

## 2. Responsibilities

1. Read the events of a card.
2. Find events that the user did not want.
3. Change values and states only from the expected state.

## 3. Key Methods

| Method | What it does |
|---|---|
| `findUnwanted()` | Denied or unticked events of these emails |
| `setApproved()` | Saves the approved values and the tick |
| `change()` | From one state to another; 0 when somebody was faster |
| `deleteAllOf()` | For a disconnected user |

### Example

```text
change(key, STARTED, DONE, null) -> 1
change(key, STARTED, DONE, null) -> 0   (it is DONE already)
```

## 4. Dependencies

- Uses: Spring Data JPA.
- Called by: `ApprovalService`.
- Collaborates with: `CalendarChange`.

## 5. Position in Workflow

- Called when: a card is saved, decided or carried out.
- Gets data from: PostgreSQL.
- Gives data to: `ApprovalService`.

## 6. Important Notes

- Business rules: a later brief does not propose an unwanted event again.
- Design patterns: compare and set in the database.
- Things to be careful about: the queries clear the persistence context, so read an entity again after a change.

## 7. My Understanding

The clerk who changes a line only when it still says what the visitor claims.
