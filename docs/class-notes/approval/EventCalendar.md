# EventCalendar

[Back to the index](../README.md)

[EventCalendar.java](../../../backend/src/main/java/com/claudeduet/approval/EventCalendar.java) · `@Component` (package `approval`)

## 1. Purpose

- Exists to: read what is in the calendar around a proposed event.
- Solves: both the same meeting and overlaps can only be found with a complete list of that day.

## 2. Responsibilities

1. Read the whole day of the start, and until the end.
2. Turn the answer into `Busy` in the zone of the user.

## 3. Key Methods

| Method | What it does |
|---|---|
| `around()` | The events, or empty when the answer is not complete |
| `search()` | Events with a word, up to one year ahead |
| `find()` | One event by its ID, as `ExistingEvent` |
| `zone()` | The time zone of the user |

### Example

| Calendar | Result |
|---|---|
| 3 events | 3 `Busy` |
| no events | empty list |
| an error, or more events than one answer holds | no answer: nothing is proposed |

## 4. Dependencies

- Uses: `ToolExecutor`, `UserClock`.
- Called by: `MeetingProposals`, `EventToMove`, `EventMaker`.
- Collaborates with: `CalendarConnector`, behind the tool.

## 5. Position in Workflow

- Called when: before a card appears, after a change of a time, and just before creating.
- Gets data from: Google Calendar through the tool `calendar_list_events`.
- Gives data to: `SameMeeting`.

## 6. Important Notes

- Business rules: half a list counts as no list, because the same meeting could be in the other half.
- Design patterns: adapter.
- Things to be careful about: an empty list and an unreadable calendar are two different results.

## 7. My Understanding

It opens the calendar at one page and says honestly when the page is torn.
