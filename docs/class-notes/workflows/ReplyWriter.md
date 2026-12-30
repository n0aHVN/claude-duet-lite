# ReplyWriter

[Back to the index](../README.md)

[ReplyWriter.java](../../../backend/src/main/java/com/claudeduet/workflows/ReplyWriter.java) · `@Component` (package `workflows`)

## 1. Purpose

- Exists to: let the model write the text of a reply, or say why it cannot.
- Solves: the model writes well, but must not decide about recipient, subject or sending.

## 2. Responsibilities

1. Make one call with the prompt `reply-writing/v1`.
2. Check action and text, with one correction.

## 3. Key Methods

| Method | What it does |
|---|---|
| `write()` | The checked answer; empty after two wrong ones |
| `check()` | A text only with `WRITE`, and never the unchanged text of the card; `USE_CARD` only while a card waits |

### Example

```json
{ "action": "WRITE", "text": "Hi Lan, I can join at 22:00. Best regards" }
{ "action": "ASK_WHAT", "text": "none" }
```

## 4. Dependencies

- Uses: `CheckedCall`, `OutputValidator`, `PromptTemplate`, `ApprovalService.isText()`.
- Called by: `ReplyWorkflow`.
- Collaborates with: `OpenRouterClient`, which uses the routing model for it.

## 5. Position in Workflow

- Called when: the email to answer was opened.
- Gets data from: `ReplyWorkflow`: email, request, earlier messages, text of the waiting card.
- Gives data to: `ReplyWorkflow`.

## 6. Important Notes

- Business rules: 1 to 2,000 characters. The prompt forbids promises that the user did not ask for.
- Design patterns: structured output with validation.
- Things to be careful about: the check cannot see a wrong promise in a text; the user on the card is the control for that.

## 7. My Understanding

It is the secretary who writes the letter, but has no stamps.
