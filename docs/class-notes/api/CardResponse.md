# CardResponse

[Back to the index](../README.md)

[CardResponse.java](../../../backend/src/main/java/com/claudeduet/api/CardResponse.java) · record (package `api`)

## 1. Purpose

- Exists to: describe a card for the page.
- Solves: the page needs words and times, not database rows.

## 2. Responsibilities

1. Hold what the user must see before approving: recipient, subject, text, answered email, warning, time limit; for events each value, its source, overlaps and result, for a move the old times, and which card a corrected one replaces.

## 3. Key Methods

| Method | What it does |
|---|---|
| `of()` | Builds it from card, run and sources; null without a card |

### Example

```json
{ "kind": "REPLY", "state": "WAITING", "recipient": "lan@example.com", "subject": "Re: Alpha", "text": "I can join.", "warning": null }
```

## 4. Dependencies

- Uses: `Card`, `EventsDraft`, `FoundEntries.sourceLine()`.
- Called by: `RunController`, `ConversationController`, `ApprovalController`.
- Collaborates with: `frontend/lib/card.ts` and `frontend/lib/events.ts`.

## 5. Position in Workflow

- Called when: an answer with a card is sent to the page.
- Gets data from: `ApprovalService`.
- Gives data to: the page.

## 6. Important Notes

- Business rules: content is null after a disconnect.
- Design patterns: DTO.
- Things to be careful about: `toString()` shows no content.

## 7. My Understanding

It is the printed form of the card.
