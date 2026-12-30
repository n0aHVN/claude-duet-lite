# ApprovalService

[Back to the index](../README.md)

[ApprovalService.java](../../../backend/src/main/java/com/claudeduet/approval/ApprovalService.java) · `@Service` (package `approval`)

## 1. Purpose

- Exists to: keep the cards on which the user approves an email, and decide which change of a card is allowed.
- Solves: an approval must belong to one user, one run, one exact content and a short time. No model and no page can decide that.

## 2. Responsibilities

1. Save a card with its encrypted text, and replace an older one that still waits.
2. Read a card, only for its owner.
3. Approve, deny and expire a card, each in one update of the database.
4. End the run again with the result, in the same transaction.

## 3. Key Methods

| Method | What it does |
|---|---|
| `save()` | Saves a card at the end of its run |
| `find(), ofRuns(), waiting()` | Read cards; `waiting()` gives only one that can be approved right now |
| `approve()` | True only for the first decision in time; sets the state to `SENDING` |
| `deny(), expire()` | End a card without sending |
| `sent(), failed(), unknown()` | The result of a sending |
| `isText(), isSubject()` | The limits: text 1 to 2,000 characters, subject 1 to 200 in one line |
| `forget()` | When Google is disconnected: waiting cards are cancelled and all content is deleted |

### Example

```text
WAITING ──approve()──► SENDING ──► SENT | FAILED | UNKNOWN
   └──► DENIED | EXPIRED | REPLACED | CANCELLED
```

Two clicks at the same time: both call `approve()`, the database changes the row for one of them, and the other gets `false`.

## 4. Dependencies

- Uses: `ApprovalRepository`, `OutgoingEmailRepository`, `RunRepository`, `TokenCipher`, `Fingerprint`, `AuditTrail`, setting `app.approval.valid-for`.
- Called by: `RunService`, `EmailSender`, `ReplyWorkflow`, `NewEmailWorkflow`, `RunController`, `ConversationController`, `ApprovalController`, `GoogleConnectionService`.
- Collaborates with: `ToolExecutor`, which checks the same approval again before it sends.

## 5. Position in Workflow

- Called when: a run ends with an email, a chat is loaded, or the user presses a button.
- Gets data from: `ReplyWorkflow` or `NewEmailWorkflow` (the draft) and the user (the decision).
- Gives data to: the chat page as `Card`, and `EmailSender`.

## 6. Important Notes

- Business rules: a card is valid for 15 minutes. Only one card of a conversation waits. A decided card never changes again, except from `SENDING` to its result.
- Design patterns: state machine; compare-and-set in the database.
- Things to be careful about: no timer ends a card: `expire()` runs whenever cards are read. The state is checked by the update itself, never by reading first.

## 7. My Understanding

It is the notary: it writes down what exactly was agreed, until when it holds, and lets nobody sign twice.
