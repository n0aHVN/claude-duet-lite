# CalendarChange

[Back to the index](../README.md)

[CalendarChange.java](../../../backend/src/main/java/com/claudeduet/persistence/CalendarChange.java) · `@Entity` (package `persistence`)

## 1. Purpose

- Exists to: store one event of a card and what became of it.
- Solves: each event has its own tick, values and result.

## 2. Responsibilities

1. Hold the encrypted values and their fingerprint.
2. Hold tick, state and reason.
3. Hold the kind: `CREATE`, or `MOVE` with the ID and version of the event.

## 3. Key Methods

| Method | What it does |
|---|---|
| `getState()` | `PROPOSED`, `STARTED`, `DONE`, `NOT_DONE` or `UNKNOWN` |
| `getReason()` | Only for `NOT_DONE` |

### Example

| position | ticked | state | reason |
|---|---|---|---|
| 1 | yes | `DONE` | |
| 2 | yes | `NOT_DONE` | `ALREADY_THERE` |
| 3 | no | `PROPOSED` | |
| 4, a move | yes | `NOT_DONE` | `EVENT_CHANGED` |

## 4. Dependencies

- Uses: JPA.
- Called by: `ApprovalService`.
- Collaborates with: `Approval`, the card that it belongs to.

## 5. Position in Workflow

- Called when: a card is saved, approved and carried out.
- Gets data from: `ApprovalService`.
- Gives data to: `Card`.

## 6. Important Notes

- Business rules: the source email is empty for an event that the user described. Deleted when the user disconnects Google.
- Design patterns: entity with a combined key of card and position.
- Things to be careful about: it has no setters; only the queries of its repository change it, each with the expected old state.

## 7. My Understanding

One line of the checklist, with its tick and its receipt.
