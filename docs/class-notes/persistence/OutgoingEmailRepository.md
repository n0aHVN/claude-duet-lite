# OutgoingEmailRepository

[Back to the index](../README.md)

[OutgoingEmailRepository.java](../../../backend/src/main/java/com/claudeduet/persistence/OutgoingEmailRepository.java) · repository interface (package `persistence`)

## 1. Purpose

- Exists to: save, change and delete the content of cards.
- Solves: the edited text replaces the old one, and a disconnect deletes everything.

## 2. Responsibilities

1. Save what the user approved.
2. Save what Gmail confirmed.
3. Delete all content of a user.

## 3. Key Methods

| Method | What it does |
|---|---|
| `setContent()` | Subject and text as approved |
| `setSent()` | ID and time of the sent email |
| `deleteAllOf()` | When Google is disconnected |

### Example

```text
setContent(5c1e…, "Re: Alpha", encrypted("I can join at 22:15."))   before the sending
```

## 4. Dependencies

- Uses: `OutgoingEmail`.
- Called by: `ApprovalService`.
- Collaborates with: PostgreSQL.

## 5. Position in Workflow

- Called when: a card is approved, sent or forgotten.
- Gets data from: `ApprovalService`.
- Gives data to: PostgreSQL.

## 6. Important Notes

- Business rules: the recipient is never changed.
- Design patterns: repository.
- Things to be careful about: call it only in the transaction that changes the state.

## 7. My Understanding

It is the drawer with the envelopes.
