# ConversationService

[Back to the index](../README.md)

[ConversationService.java](../../../backend/src/main/java/com/claudeduet/conversation/ConversationService.java) · Spring service (package `conversation`)

## 1. Purpose

- Exists to: receive every message before any model is called.
- Solves: "Who sent it?" can only be understood together with the reply before it.

## 2. Responsibilities

1. Refuse a conversation that is unknown or belongs to another user.
2. Load the last 5 exchanges and the emails and events that they named.
3. Save the message as a `run`, and a new `conversation` when there was none.
4. Hand both to `RunService`.
5. Give the chat the latest conversation when the page loads.

## 3. Key Methods

| Method | What it does |
|---|---|
| `send()` | One message: check, load, save, then run it |
| `load()` | The context of a conversation |
| `latest()` | The newest conversation with up to 100 messages, also those of the app |
| `unread()` | Messages of the app that no page has shown yet |

### Example

```text
conversation c1:  "What is my latest email?"  → "It is about the budget. Sources: …"
send(user, "Who sent it?", c1)
  → load:  1 exchange, item S1 = the email of the reply, last reply = ANSWER
  → save:  run { request: "Who sent it?", conversation: c1, previous run: the first one }
  → RunService.start(run, context)

send(user, "Who sent it?", null)      → a new conversation without exchanges
send(user, "Who sent it?", c-of-ben)  → InvalidConversationException, nothing is saved
```

## 4. Dependencies

- Uses: `EmailSender` and `EventMaker` (what became of a card, before the chat is read), `ConversationRepository`, `RunRepository`, `EvidenceRepository`, `RouteDecisionRepository`.
- Called by: `RunController`, `ConversationController`, `MessageController`.
- Collaborates with: `RunService`, which gets the message and its context.

## 5. Position in Workflow

- Called when: a message arrives, and when the chat page loads.
- Gets data from: the browser and the database.
- Gives data to: `RunService`, as a `Run` and a `ConversationContext`.

## 6. Important Notes

- Business rules: messages of the app never enter the context, so text of an email cannot reach the model as an earlier question. A message without a reply is left out of the context. While the app keeps asking back, the first question always stays, because it says what the task is. A reply such as "Gmail did not answer" does not close an open question, so the user can send the answer again.
- Design patterns: application service.
- Things to be careful about: a continued run gets the conversation as it was when its message was sent. No transaction may stay open while the model works, so only saving the message is in one.

## 7. My Understanding

It is the receptionist: it knows who is speaking and what was said before, and only then passes the message on.
