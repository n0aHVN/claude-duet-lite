# NewEmailWorkflow

[Back to the index](../README.md)

[NewEmailWorkflow.java](../../../backend/src/main/java/com/claudeduet/workflows/NewEmailWorkflow.java) · `@Component` (package `workflows`)

## 1. Purpose

- Exists to: go from a request such as "Write to lan@example.com and ask …" to a card.
- Solves: a free email could carry mailbox content away. So this workflow never sees an email, an event or an answer of the app.

## 2. Responsibilities

1. Check the permission to send first.
2. Collect only the messages that the user wrote for this email.
3. Let `NewEmailWriter` write, then let `TypedAddresses` select the address.
4. Hand over a `Draft`, or ask, or say why it is not possible.

## 3. Key Methods

| Method | What it does |
|---|---|
| `run()` | All stages; returns an `Outcome` |
| `messages()` | This message, those that it answers, and the request of an email that was not sent |

### Example

| Case | How the run ends |
|---|---|
| Written, one address | `WAITING_APPROVAL` / `APPROVAL_REQUIRED`, with a card |
| No address, several, or nothing to say | `COMPLETED` / `HANDED_OVER`, with a question |
| "Yes, send it" | `COMPLETED` / `USE_CARD`: only the button sends |
| "Send Lan a summary of my latest email" | `COMPLETED` / `EMAIL_NOT_POSSIBLE` |
| No permission | `FAILED` / `SENDING_NOT_ALLOWED` |

## 4. Dependencies

- Uses: `NewEmailWriter`, `TypedAddresses`, `ApprovalService`, `GoogleConnectionService`, `RunRepository`.
- Called by: `RunService`.
- Collaborates with: `EmailSender`, which sends later and separately.

## 5. Position in Workflow

- Called when: the policy engine selected the workflow `new-email`.
- Gets data from: `RunService`: run, whether the message continues the conversation, budget.
- Gives data to: `RunService`, which ends the run and saves the card in one transaction.

## 6. Important Notes

- Business rules: messages of the app are never among the collected ones. It cannot send and has no tool to read. A waiting card of a reply is ignored, because its text can hold words of an email.
- Design patterns: fixed pipeline.
- Things to be careful about: do not give it `ConversationContext`; that holds answers and details of emails.

## 7. My Understanding

It writes a letter from dictation only: what the user did not say cannot be in it.
