# NewEvent

[Back to the index](../../README.md)

[NewEvent.java](../../../../backend/src/main/java/com/claudeduet/connectors/calendar/NewEvent.java) · record (package `connectors.calendar`)

## 1. Purpose

- Exists to: hold everything that the connector writes into the calendar.
- Solves: a record without a field for guests cannot invite anybody.

## 2. Responsibilities

1. Hold title, start, end, location and description.

## 3. Key Methods

| Method | What it does |
|---|---|
| `toString()` | Shows no content |

### Example

```text
Alpha meeting, 2026-12-31T10:00+07:00[Asia/Ho_Chi_Minh], 11:00, Room 3, From the email "Alpha" of Lan
```

## 4. Dependencies

- Uses: `java.time` only.
- Called by: `McpServerConfig` makes it from the arguments of the tool.
- Collaborates with: `CalendarConnector.create()`.

## 5. Position in Workflow

- Called when: an approved event is created.
- Gets data from: the tool `calendar_create_event`.
- Gives data to: `CalendarConnector`.

## 6. Important Notes

- Business rules: no guests, no reminders, no repetition.
- Design patterns: value object; safety by a missing field.
- Things to be careful about: an empty location is not sent to Google.

## 7. My Understanding

A form that has no line for "invite others", so nobody can fill it in by mistake.
