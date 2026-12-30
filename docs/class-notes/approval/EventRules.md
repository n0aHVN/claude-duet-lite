# EventRules

[Back to the index](../README.md)

[EventRules.java](../../../backend/src/main/java/com/claudeduet/approval/EventRules.java) · final class, static methods (package `approval`)

## 1. Purpose

- Exists to: be the only place that says which values an event may have.
- Solves: the same rules are needed before a card appears, while the user edits it and after Approve.

## 2. Responsibilities

1. Check title, location and times.
2. Read dates and times, and refuse impossible ones.

## 3. Key Methods

| Method | What it does |
|---|---|
| `check() / checkTimes()` | The first problem, or none |
| `time() / date() / timeOfDay()` | The value, or null when it does not exist |
| `fits()` | Whether a named weekday fits the date |

### Example

| Value | Result |
|---|---|
| 2027-02-30 | `TIME_NOT_REAL` |
| start yesterday | `IN_THE_PAST` |
| start in 13 months | `TOO_FAR` |
| end before start | `END_BEFORE_START` |
| 30 hours long | `TOO_LONG` |
| another title for a moved event | `NOT_EDITABLE`, found by `EventMaker` |

## 4. Dependencies

- Uses: `java.time` only.
- Called by: `MeetingReader`, `MeetingProposals`, `EventMaker`.
- Collaborates with: `InvalidEventsException`, which carries the problem.

## 5. Position in Workflow

- Called when: a value comes from a model or from the page.
- Gets data from: the caller.
- Gives data to: the caller: a code that the page turns into a sentence.

## 6. Important Notes

- Business rules: future, at most one year ahead, at most 24 hours, title 1 to 200 characters in one line.
- Design patterns: single source of rules.
- Things to be careful about: a time can be missing on the day on which the clocks change.

## 7. My Understanding

The bouncer at the calendar's door, with one list for everybody.
