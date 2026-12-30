# SameMeeting

[Back to the index](../README.md)

[SameMeeting.java](../../../backend/src/main/java/com/claudeduet/approval/SameMeeting.java) · final class, static methods (package `approval`)

## 1. Purpose

- Exists to: say whether a proposed event is in the calendar already, or only at the same time as another one.
- Solves: without it every brief would propose the same meeting again.

## 2. Responsibilities

1. Compare titles and starts.
2. Find the events that overlap.

## 3. Key Methods

| Method | What it does |
|---|---|
| `is() / isIn()` | Same day and same title, or same start and a word in common |
| `sameTitle() / similarTitle()` | Compare two titles |
| `overlaps()` | Events at the same time, without those of whole days and without the event that is moved |

### Example

| Proposed | In the calendar | Result |
|---|---|---|
| Alpha meeting, Thu 10:00 | Alpha meeting, Thu 14:00 | same |
| Alpha meeting, Thu 10:00 | Alpha sync, Thu 10:00 | same |
| Alpha meeting, Thu 10:00 | Design review, Thu 10:30 | overlap |

## 4. Dependencies

- Uses: `TitleWords`.
- Called by: `MeetingProposals`, `EventToMove`, `EventWorkflow`, `EventMaker`.
- Collaborates with: `EventCalendar`.

## 5. Position in Workflow

- Called when: before a card appears, and again just before an event is created.
- Gets data from: `EventCalendar`.
- Gives data to: the caller: yes, no or a list of overlaps.

## 6. Important Notes

- Business rules: the same meeting is not proposed; an overlap is only a warning.
- Design patterns: pure rules, without a model.
- Things to be careful about: a meeting with another title and another start is not recognized.

## 7. My Understanding

It is the look into the calendar that a careful person takes before writing something down twice.
