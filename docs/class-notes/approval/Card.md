# Card

[Back to the index](../README.md)

[Card.java](../../../backend/src/main/java/com/claudeduet/approval/Card.java) · record (package `approval`)

## 1. Purpose

- Exists to: give the page and the sender one view of an approval and its email or events.
- Solves: the two tables behind it stay inside the package.

## 2. Responsibilities

1. Hold state, content and times.
2. Know addresses that nobody reads.

## 3. Key Methods

| Method | What it does |
|---|---|
| `noReplyAddress()` | True for addresses such as `no-reply@example.com`; the page then warns |
| `Event.isMove()` | True when the line moves an event that exists |
| `hasOwnEvents()` | True when the user described the events, so that no email is behind them |

### Example

```text
Card[SEND_REPLY, WAITING]: recipient lan@example.com, expiresAt 15:20, decidedAt null
Card[CHANGE_CALENDAR, WAITING]: 2 events, fromBrief true, expiresAt 08:20, decidedAt null
```

## 4. Dependencies

- Uses: `Approval`, `Draft`, `EventsDraft`.
- Called by: `ApprovalService` creates it; `EmailSender`, `ReplyWorkflow`, `OwnEventWorkflow` and `CardResponse` read it.
- Collaborates with: `frontend/components/EmailCard.tsx`, and `EventsCard.tsx`, which show it.

## 5. Position in Workflow

- Called when: cards are read.
- Gets data from: the tables `approval` and `outgoing_email`.
- Gives data to: the API.

## 6. Important Notes

- Business rules: `replaces` is the card that this one corrected. `email` is null for a card with events, and after Google was disconnected.
- Design patterns: read model.
- Things to be careful about: a missing email is not an error: the card then only says what happened.

## 7. My Understanding

It is the card on the screen, before it gets its colours.
