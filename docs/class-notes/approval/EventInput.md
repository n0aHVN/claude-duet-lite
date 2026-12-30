# EventInput

[Back to the index](../README.md)

[EventInput.java](../../../backend/src/main/java/com/claudeduet/approval/EventInput.java) · record (package `approval`)

## 1. Purpose

- Exists to: carry one ticked event as the user saw it on the card.
- Solves: the user can edit the values, so the app must create what was on the screen and not what it proposed.

## 2. Responsibilities

1. Hold position, title, start, end and location as text.

## 3. Key Methods

| Method | What it does |
|---|---|
| `toString()` | Shows only the position |

### Example

```json
{ "position": 1, "title": "Alpha", "start": "2026-12-31T10:00", "end": "2026-12-31T10:30", "location": "Room 3" }
```

## 4. Dependencies

- Uses: nothing.
- Called by: `ApprovalController` receives it, `EventMaker` checks it.
- Collaborates with: `EventRules`.

## 5. Position in Workflow

- Called when: the user presses **Approve and create**, or changes a time.
- Gets data from: the page.
- Gives data to: `EventMaker`.

## 6. Important Notes

- Business rules: it has no field for guests, zone or description.
- Design patterns: request object.
- Things to be careful about: the times are text until `EventRules` has read them.

## 7. My Understanding

What the user's finger points at when they say "this one, like this".
