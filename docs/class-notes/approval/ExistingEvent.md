# ExistingEvent

[Back to the index](../README.md)

[ExistingEvent.java](../../../backend/src/main/java/com/claudeduet/approval/ExistingEvent.java) · record (package `approval`)

## 1. Purpose

- Exists to: hold an event of the calendar as it is now.
- Solves: before a move, more must be known than a list shows: who created it, guests, repetition and version.

## 2. Responsibilities

1. Hold ID, version and times in the zone of the user.
2. Say whether it may be moved.

## 3. Key Methods

| Method | What it does |
|---|---|
| `canBeMoved()` | True when the user created it, it has no guests, is not repeated or all-day, and is not over |
| `toString()` | Shows no content |

### Example

```text
Alpha, created by the user, no guests, Monday 21:00 to 22:00  -> canBeMoved = true
Alpha, 3 guests                                               -> canBeMoved = false
```

## 4. Dependencies

- Uses: `java.time` only.
- Called by: `EventCalendar` makes it; `EventToMove`, `MeetingProposals` and `EventMaker` read it.
- Collaborates with: `FoundEvent`, the same event as the connector gives it.

## 5. Position in Workflow

- Called when: an event is read by its ID.
- Gets data from: `EventCalendar`.
- Gives data to: `EventToMove`, and `EventMaker` after an unclear answer.

## 6. Important Notes

- Business rules: these are the rules of FR-044.
- Design patterns: value object.
- Things to be careful about: the version changes with every change of the event, also of its title.

## 7. My Understanding

The file card of one event, with a stamp: may be moved, or not.
