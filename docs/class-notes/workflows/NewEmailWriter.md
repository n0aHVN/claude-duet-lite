# NewEmailWriter

[Back to the index](../README.md)

[NewEmailWriter.java](../../../backend/src/main/java/com/claudeduet/workflows/NewEmailWriter.java) · `@Component` (package `workflows`)

## 1. Purpose

- Exists to: let the model write subject and text of a new email, or say why it cannot.
- Solves: the model writes well, but must not decide about address or sending.

## 2. Responsibilities

1. Make one call with the prompt `email-writing/v1`.
2. Check action, subject and text, with one correction.

## 3. Key Methods

| Method | What it does |
|---|---|
| `write()` | The checked answer; empty after two wrong ones |
| `check()` | Subject and text only with `WRITE`, within their limits and not unchanged; `USE_CARD` only while a card waits |

### Example

```json
{ "action": "WRITE", "person": "Lan", "subject": "Meeting on Friday", "text": "Hi Lan, can we meet on Friday at 10:00? Best regards" }
{ "action": "NEEDS_MAILBOX", "person": "none", "subject": "none", "text": "none" }
```

## 4. Dependencies

- Uses: `CheckedCall`, `OutputValidator`, `PromptTemplate`, limits of `ApprovalService`.
- Called by: `NewEmailWorkflow`.
- Collaborates with: `OpenRouterClient`, which uses the routing model for it.

## 5. Position in Workflow

- Called when: the permission to send is there.
- Gets data from: `NewEmailWorkflow`: messages of the user, subject and text of the waiting card, date.
- Gives data to: `NewEmailWorkflow`.

## 6. Important Notes

- Business rules: subject 1 to 200 characters in one line, text 1 to 2,000. The answer has no field for an address.
- Design patterns: structured output with validation.
- Things to be careful about: the check cannot see a wrong promise in a text; the user on the card is the control for that.

## 7. My Understanding

The same secretary as `ReplyWriter`, but this one was never allowed to open the mailbox.
