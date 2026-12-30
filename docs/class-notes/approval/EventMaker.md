# EventMaker

[Back to the index](../README.md)

[EventMaker.java](../../../backend/src/main/java/com/claudeduet/approval/EventMaker.java) · `@Component` (package `approval`)

## 1. Purpose

- Exists to: create or move the approved events once each, and find out what became of them.
- Solves: one press can create five events, and each of them can succeed, fail or stay unknown.

## 2. Responsibilities

1. Check the values that were on the screen.
2. Let `ApprovalService` take the approval, then create one event after the other.
3. Look again for the same meeting just before each creation.
4. After an unclear answer look for the event by its ID.
5. Move an event only while it has the version of the card; after an unclear answer look at its time.
6. Clear up a creation that was interrupted.

## 3. Key Methods

| Method | What it does |
|---|---|
| `approve()` | The whole way of the button **Approve and create** or **Approve and move** |
| `look()` | Problems and overlaps after a change of a time; changes nothing |
| `settle()` | Before a chat is shown: ends what a restart interrupted |

### Example

| Answer of Google | Event found by its ID | State |
|---|---|---|
| Created | not asked | `DONE` |
| Refused | not asked | `NOT_DONE`, `REFUSED` |
| Lost | yes | `DONE` |
| Lost | no | `UNKNOWN` |
| Move refused, because the event has changed since | not asked | `NOT_DONE`, `EVENT_CHANGED` |
| Move lost | it has the new time | `DONE` |
| Not asked, the meeting is there already | not asked | `NOT_DONE`, `ALREADY_THERE` |

## 4. Dependencies

- Uses: `ApprovalService`, `ToolExecutor`, `EventCalendar`, `SameMeeting`, `EventRules`.
- Called by: `ApprovalController`, `ConversationService`.
- Collaborates with: `CalendarConnector`, which makes the ID from card and position.

## 5. Position in Workflow

- Called when: the user presses the button, changes a time, or loads the chat.
- Gets data from: the page: the ticked events as they were on the screen.
- Gives data to: `ApprovalService`: the result of each event.

## 6. Important Notes

- Business rules: never creates a second time. A problem with one event does not stop the others.
- Design patterns: at-most-once execution; reconciliation.
- Things to be careful about: `STARTED` is saved before the request goes out, so that a restart cannot forget it. When the calendar cannot be read, nothing is created.

## 7. My Understanding

The same courier as `EmailSender`, but with up to five letters and a receipt for each.
