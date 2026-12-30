# EventToMove

[Back to the index](../README.md)

[EventToMove.java](../../../backend/src/main/java/com/claudeduet/approval/EventToMove.java) · `@Component` (package `approval`)

## 1. Purpose

- Exists to: find the event of the calendar that an email moves.
- Solves: the email names a meeting, not an event. Moving the wrong one would be worse than moving none.

## 2. Responsibilities

1. Take the events of the old day, or search the words of the title in the next year when the email names no old day.
2. Keep those with a similar title and the old time.
3. When several fit, use the answer of the user, by day and time.
4. Read the one that is left, and check that it may be moved.

## 3. Key Methods

| Method | What it does |
|---|---|
| `find()` | The result: `NONE`, `ONE`, `SEVERAL`, `ALREADY_MOVED`, `NOT_MOVABLE` or `UNREADABLE` |
| `candidates()` | The events that could be meant; empty when the calendar is unreadable |
| `named()` | Those that fit the answer of the user best |

### Example

Email: "The Alpha meeting moves from Monday 21:00 to Tuesday 22:00"

| In the calendar | Result |
|---|---|
| Alpha meeting, Monday 21:00 | `ONE` |
| two Alpha events, Monday 21:00 | `SEVERAL`: the app asks |
| Alpha meeting with guests, Monday 21:00 | `NOT_MOVABLE`: both times are named |
| nothing like it | `NONE`: a new event is proposed |
| Alpha meeting, Tuesday 22:00 | `ALREADY_MOVED` |

## 4. Dependencies

- Uses: `EventCalendar`, `SameMeeting`, `TitleWords`.
- Called by: `MeetingProposals`.
- Collaborates with: `ExistingEvent`, which knows whether it may be moved.

## 5. Position in Workflow

- Called when: an email says that a meeting was moved.
- Gets data from: `MeetingReader` (title, old and new time) and the calendar.
- Gives data to: `MeetingProposals`.

## 6. Important Notes

- Business rules: only exactly one fitting event is moved. An old day in the past means a new event.
- Design patterns: pure decision by code; no model takes part.
- Things to be careful about: the answer of the user never goes to the model, because it could take the old time for the new one.

## 7. My Understanding

A clerk who looks for the right file, and asks when two have the same name.
