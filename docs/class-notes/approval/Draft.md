# Draft

[Back to the index](../README.md)

[Draft.java](../../../backend/src/main/java/com/claudeduet/approval/Draft.java) · record (package `approval`)

## 1. Purpose

- Exists to: carry the content of one email from the workflow to the card and to the sending.
- Solves: six values that always belong together.

## 2. Responsibilities

1. Hold answered email, thread, recipient, name, subject and text.
2. Say whether it is a reply or a new email.

## 3. Key Methods

| Method | What it does |
|---|---|
| `action()` | `SEND_REPLY` with an answered email, otherwise `SEND_NEW_EMAIL` |

### Example

```java
new Draft("18f2a", "thread-1", "lan@example.com", "Lan", "Re: Alpha", "I can join.").action()   // SEND_REPLY
```

## 4. Dependencies

- Uses: `Approval.Action`. It is one of the two kinds of `Proposal`.
- Called by: `ReplyWorkflow`, `ApprovalService`, `EmailSender`, `CardResponse`.
- Collaborates with: `Outcome`, which carries it to the end of the run.

## 5. Position in Workflow

- Called when: a reply was written.
- Gets data from: `ReplyWorkflow`.
- Gives data to: `ApprovalService`.

## 6. Important Notes

- Business rules: recipient and subject come from code.
- Design patterns: value object.
- Things to be careful about: `toString()` shows no content.

## 7. My Understanding

It is the filled-in letter before anybody signed it.
