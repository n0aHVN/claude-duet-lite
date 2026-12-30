# ApprovalService

[Back to the index](../README.md)

[ApprovalService.java](../../../backend/src/main/java/com/claudeduet/approval/ApprovalService.java) · `@Service` (package `approval`)

## 1. Purpose

- Exists to: keep the cards on which the user approves an email, new events or moved events, and decide which change of a card is allowed.
- Solves: an approval must belong to one user, one run, one exact content and a short time. No model and no page can decide that.

## 2. Responsibilities

1. Save a card with its encrypted content, and replace an older one of the same kind that still waits.
2. Read a card, only for its owner.
3. Approve, deny and expire a card, each in one update of the database.
4. End the run again with the result, in the same transaction.

## 3. Key Methods

| Method | What it does |
|---|---|
| `save()` | Saves a card at the end of its run |
| `find(), ofRuns(), waiting()` | Read cards; `waiting()` gives only one that can be approved right now |
| `waitingKinds()` | Which kinds of card wait: reply, new email, events from emails, own events |
| `waitingEvents(), waitingOwnEvents()` | The waiting events from emails; the cards with events that the user described |
| `approve()` | True only for the first decision in time; sets the state to `SENDING` |
| `unwanted()` | Events that the user denied or left out before, so a later brief does not propose them again |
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

- Uses: `ApprovalRepository`, `OutgoingEmailRepository`, `CalendarChangeRepository`, `RunRepository`, `TokenCipher`, `Fingerprint`, `AuditTrail`, setting `app.approval.valid-for`.
- Called by: `RunService`, `EmailSender`, `EventMaker`, `EventWorkflow`, `OwnEventWorkflow`, `BriefWorkflow`, `ReplyWorkflow`, `NewEmailWorkflow`, `RunController`, `ConversationController`, `ApprovalController`, `GoogleConnectionService`.
- Collaborates with: `ToolExecutor`, which checks the same approval again before it sends.

## 5. Position in Workflow

- Called when: a run ends with an email, a chat is loaded, or the user presses a button.
- Gets data from: `ReplyWorkflow` or `NewEmailWorkflow` (the draft) and the user (the decision).
- Gives data to: the chat page as `Card`, and `EmailSender`.

## 6. Important Notes

- Business rules: a card is valid for 15 minutes. At most one card with an email waits in a conversation. Events of a brief replace those of an earlier brief, and a corrected card replaces only the card that it names. The result of a card below a brief is added to the brief; it does not replace it. A decided card never changes again, except from `SENDING` to its result.
- Design patterns: state machine; compare-and-set in the database.
- Things to be careful about: no timer ends a card: `expire()` runs whenever cards are read. The state is checked by the update itself, never by reading first.

## 7. My Understanding

It is the notary: it writes down what exactly was agreed, until when it holds, and lets nobody sign twice.
