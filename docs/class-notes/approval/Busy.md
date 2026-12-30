# Busy

[Back to the index](../README.md)

[Busy.java](../../../backend/src/main/java/com/claudeduet/approval/Busy.java) · record (package `approval`)

## 1. Purpose

- Exists to: describe an event that is in the calendar already.
- Solves: Google gives times with offsets and days without times. For a comparison both need one form.

## 2. Responsibilities

1. Hold ID, title, start, end and whether it lasts whole days.

## 3. Key Methods

| Method | What it does |
|---|---|
| `toString()` | Shows no content |

### Example

```text
Design review, 2026-12-31T10:30 to 11:30, allDay = false
Birthday, 2026-12-31T00:00 to 2027-01-01T00:00, allDay = true
```

## 4. Dependencies

- Uses: nothing.
- Called by: `EventCalendar` makes it; `SameMeeting`, `EventToMove` and `MeetingProposals` read it.
- Collaborates with: `EventValues.Overlap`.

## 5. Position in Workflow

- Called when: the calendar was read.
- Gets data from: `EventCalendar`.
- Gives data to: `SameMeeting`.

## 6. Important Notes

- Business rules: an event of whole days never counts as an overlap.
- Design patterns: value object.
- Things to be careful about: times are local times of the user.

## 7. My Understanding

A coloured block in the calendar that is already taken.
