# OwnEventWorkflow

[Back to the index](../README.md)

[OwnEventWorkflow.java](../../../backend/src/main/java/com/claudeduet/workflows/OwnEventWorkflow.java) · `@Component` (package `workflows`)

## 1. Purpose

- Exists to: prepare events that the user describes in the chat, or correct those that still wait.
- Solves: lunch with a friend has no email, but the user wants it in the calendar too.

## 2. Responsibilities

1. Check the permission first.
2. Let `OwnEventReader` read the message, together with the earlier ones that it completes.
3. Look for a fitting email when the message has no day and no start.
4. Let `MeetingProposals` decide, and end with a card, a question or a reason.
5. For a correction, make a new card that replaces the old one.

## 3. Key Methods

| Method | What it does |
|---|---|
| `run()` | The whole workflow, up to the card |
| `correct()` | A corrected card; the old one stays when a correction does not fit |
| `merged()` | Old values with the corrected ones; a new start keeps the length |
| `earlier()` | The messages that this one completes |

### Example

```text
User: Add lunch with Nam to my calendar
App:  When is "Lunch with Nam"? Tell me the day and the start.           -> question
User: Friday at 12
App:  I prepared an event from your message. Please check the card. …    -> WAITING_APPROVAL, card 1
User: make it 13:00 instead
App:  I corrected the card. …                                            -> WAITING_APPROVAL, card 2 replaces card 1
```

## 4. Dependencies

- Uses: `OwnEventReader`, `EventWorkflow` (search for an email), `MeetingProposals`, `ApprovalService`, `GoogleConnectionService`, `RunRepository`.
- Called by: `RunService`.
- Collaborates with: `EventText`, `TypedAddresses.isQuestion()`.

## 5. Position in Workflow

- Called when: `PolicyEngine` selected the workflow `own-event`.
- Gets data from: messages of the user and the cards that wait.
- Gives data to: `RunService`: an `Outcome` with `EventsDraft`.

## 6. Important Notes

- Business rules: messages of the app are skipped when it looks for earlier ones. At most 5 events on a card; repeated and all-day events are left out with a reason. It cannot create, move or delete anything.
- Design patterns: fixed workflow with one model call for reading.
- Things to be careful about: never give an answer of the app to the model, because it can hold words of an email.

## 7. My Understanding

It fills in the same form as `EventWorkflow`, but the user dictates it.
