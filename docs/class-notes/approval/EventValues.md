# EventValues

[Back to the index](../README.md)

[EventValues.java](../../../backend/src/main/java/com/claudeduet/approval/EventValues.java) · record (package `approval`)

## 1. Purpose

- Exists to: hold what a calendar event will have.
- Solves: the card, the fingerprint and the created event must all be about the same values.

## 2. Responsibilities

1. Hold title, start, end, zone, location, description, the mark for a default end, and overlaps; for a move also the old start and end.
2. Turn itself into JSON for encryption, and back.

## 3. Key Methods

| Method | What it does |
|---|---|
| `edited()` | The same event with what the user typed on the card |
| `toJson() / ofJson()` | For the encrypted column |

### Example

```text
Alpha meeting, 2026-12-31T10:00 to 11:00, Asia/Ho_Chi_Minh, Room 3, endIsDefault = true
```

## 4. Dependencies

- Uses: `JsonMapper`.
- Called by: `ApprovalService`, `EventMaker`, `MeetingProposals`, `CardResponse`.
- Collaborates with: `Fingerprint`, which covers every value that is created.

## 5. Position in Workflow

- Called when: a meeting becomes a proposed event, and again when the user approves.
- Gets data from: `MeetingProposals`, then the card.
- Gives data to: `EventMaker`.

## 6. Important Notes

- Business rules: the user can edit title, start, end and location, never zone or description. Of a move only start and end can be edited.
- Design patterns: immutable value object.
- Things to be careful about: `toString()` shows no content, so a log line reveals nothing.

## 7. My Understanding

It is the filled form of one event, before anybody hands it in.
