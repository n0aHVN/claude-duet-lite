# EventWorkflow

[Back to the index](../README.md)

[EventWorkflow.java](../../../backend/src/main/java/com/claudeduet/workflows/EventWorkflow.java) · `@Component` (package `workflows`)

## 1. Purpose

- Exists to: prepare a calendar event from one email that the user named.
- Solves: a meeting in an older email never shows up in the brief, so the user must be able to ask for it.

## 2. Responsibilities

1. Check the permission first.
2. Find and open the email, read its meetings, let `MeetingProposals` decide.
3. End with a card, a question or a reason.

## 3. Key Methods

| Method | What it does |
|---|---|
| `run()` | The whole workflow, up to the card |
| `search()` | For `OwnEventWorkflow`: the same with a message without day and time; empty when no email fits |
| `outcome()` | Which ending fits the proposals |

### Example

```text
User: Add the Alpha meeting from Lan's email to my calendar
App:  I prepared an event from this email. Please check the card. …      -> WAITING_APPROVAL

User: Add the lunch from Nam's email
App:  When is "Lunch"? The email gives no clear day and start. …         -> question
```

## 4. Dependencies

- Uses: `EmailTarget`, `MeetingReader`, `MeetingProposals`, `ApprovalService`, `GoogleConnectionService`.
- Called by: `RunService`, `OwnEventWorkflow`.
- Collaborates with: `EventText`.

## 5. Position in Workflow

- Called when: `PolicyEngine` selected the workflow `email-event`.
- Gets data from: the request, the conversation and one email.
- Gives data to: `RunService`: an `Outcome` with `EventsDraft`.

## 6. Important Notes

- Business rules: it cannot create anything. An event without an email belongs to `OwnEventWorkflow`.
- Design patterns: fixed workflow with one model call for reading.
- Things to be careful about: after "Which one is it?" only code gets the answer, not the model. "yes, create it" while a card waits points to the card and makes no second one.

## 7. My Understanding

It fills in the form and puts it on the desk. Signing is not its job.
