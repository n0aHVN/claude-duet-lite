# InvalidEventsException

[Back to the index](../README.md)

[InvalidEventsException.java](../../../backend/src/main/java/com/claudeduet/approval/InvalidEventsException.java) · exception (package `approval`)

## 1. Purpose

- Exists to: say which events of a card cannot be created, and why.
- Solves: the user should correct the value on the card instead of starting again.

## 2. Responsibilities

1. Carry a position and a problem for each event.

## 3. Key Methods

| Method | What it does |
|---|---|
| `getProblems()` | The list for the page |

### Example

```json
{ "code": "INVALID_EVENTS", "problems": [ { "position": 2, "code": "END_BEFORE_START" } ] }
```

## 4. Dependencies

- Uses: `EventRules.Problem`.
- Called by: `EventMaker` throws it.
- Collaborates with: `ApprovalController`, which answers with 400.

## 5. Position in Workflow

- Called when: Approve was pressed with a wrong value or without a tick.
- Gets data from: `EventMaker`.
- Gives data to: `ApprovalController`.

## 6. Important Notes

- Business rules: the card stays open and nothing was created.
- Design patterns: exception with data.
- Things to be careful about: position is null when no event was ticked.

## 7. My Understanding

A form that comes back with the wrong fields marked in red.
