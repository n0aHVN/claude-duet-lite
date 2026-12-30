# ReplyWorkflow

[Back to the index](../README.md)

[ReplyWorkflow.java](../../../backend/src/main/java/com/claudeduet/workflows/ReplyWorkflow.java) · `@Component` (package `workflows`)

## 1. Purpose

- Exists to: go from a request such as "Reply to Lan that I can join" to a card.
- Solves: the steps are always the same, so a fixed workflow is safer than an agent.

## 2. Responsibilities

1. Check the permission to send first.
2. Find the email: named in the chat, on the waiting card, or by one search.
3. Open it and take recipient and subject from it.
4. Let `ReplyWriter` write, then hand over a `Draft`.

## 3. Key Methods

| Method | What it does |
|---|---|
| `run()` | All stages; returns an `Outcome` |
| `target()` | Which email is meant, or how the run ends without one |
| `whichOne()` | Asks with at most five emails |
| `subject()` | `Re: …`, without line breaks |
| `sendingNotAllowed()` | How a run ends without the permission; `NewEmailWorkflow` uses it too |

### Example

| Case | How the run ends |
|---|---|
| Written | `WAITING_APPROVAL` / `APPROVAL_REQUIRED`, with a card |
| Several emails fit, or the content is missing | `COMPLETED` / `HANDED_OVER`, with a question |
| "Yes, send it" | `COMPLETED` / `USE_CARD`: only the button sends |
| No permission | `FAILED` / `SENDING_NOT_ALLOWED`, before anything is read |
| Own email, or no usable sender | `COMPLETED` / `EMAIL_NOT_POSSIBLE` |

## 4. Dependencies

- Uses: `ReplyWriter`, `SearchValues`, `ToolExecutor`, `ApprovalService`, `KeptEmails`, `OutgoingMessage`, `GoogleConnectionService`.
- Called by: `RunService`.
- Collaborates with: `EmailSender`, which sends later and separately.

## 5. Position in Workflow

- Called when: the policy engine selected the workflow `email-reply`.
- Gets data from: `RunService`: run, conversation, named emails, budget.
- Gives data to: `RunService`, which ends the run and saves the card in one transaction.

## 6. Important Notes

- Business rules: it cannot send. Another reply address in the email is ignored.
- Design patterns: fixed pipeline.
- Things to be careful about: recipient and subject must never come from a model answer.

## 7. My Understanding

It prepares the letter and lays it on the table. Sending is somebody else's job.
