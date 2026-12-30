# FoundEvent

[Back to the index](../../README.md)

[FoundEvent.java](../../../../backend/src/main/java/com/claudeduet/connectors/calendar/FoundEvent.java) · record (package `connectors.calendar`)

## 1. Purpose

- Exists to: give what decides whether an event may be moved, without its content.
- Solves: title, place and guests do not have to leave the connector for this.

## 2. Responsibilities

1. Hold version, start, end, and whether it is all-day, created by the user, repeated or has guests.

## 3. Key Methods

| Method | What it does |
|---|---|
| `toString()` | Shows no content |

### Example

```text
version "v1", 2026-12-31T21:00+07:00 to 22:00, allDay false, createdByUser true, guests false, repeated false
```

## 4. Dependencies

- Uses: nothing.
- Called by: `CalendarConnector.find()` makes it; `ToolResult` turns it into JSON.
- Collaborates with: `ExistingEvent`, its form in the zone of the user.

## 5. Position in Workflow

- Called when: the tool `calendar_find_event` runs.
- Gets data from: Google Calendar.
- Gives data to: `EventCalendar`, through the tool.

## 6. Important Notes

- Business rules: guests count also when Google does not name them all.
- Design patterns: value object.
- Things to be careful about: times have an offset here; an all-day event has dates.

## 7. My Understanding

A short form with ticks in boxes, and no names.
