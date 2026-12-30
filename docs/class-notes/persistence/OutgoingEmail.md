# OutgoingEmail

[Back to the index](../README.md)

[OutgoingEmail.java](../../../backend/src/main/java/com/claudeduet/persistence/OutgoingEmail.java) · `@Entity` (package `persistence`)

## 1. Purpose

- Exists to: store the content of a card.
- Solves: content and approval are deleted at different times.

## 2. Responsibilities

1. Hold recipient, subject, encrypted text and, later, the ID of the sent email.

## 3. Key Methods

| Method | What it does |
|---|---|
| `getEncryptedText()` | The text, readable only with the key of the app |
| `getGmailMessageId()` | Null until Gmail confirmed the sending |

### Example

```text
approval 5c1e…  to lan@example.com  subject "Re: Alpha"  text (encrypted)  gmail id –
```

## 4. Dependencies

- Uses: JPA.
- Called by: `ApprovalService`.
- Collaborates with: `Approval` (same ID), `TokenCipher`.

## 5. Position in Workflow

- Called when: a card is saved or sent.
- Gets data from: `ApprovalService`.
- Gives data to: the table `outgoing_email`.

## 6. Important Notes

- Business rules: deleted when Google is disconnected; the approval stays.
- Design patterns: entity.
- Things to be careful about: recipient cannot be changed after saving.

## 7. My Understanding

It is the letter in the closed envelope.
