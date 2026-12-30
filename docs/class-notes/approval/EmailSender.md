# EmailSender

[Back to the index](../README.md)

[EmailSender.java](../../../backend/src/main/java/com/claudeduet/approval/EmailSender.java) · `@Service` (package `approval`)

## 1. Purpose

- Exists to: send an approved email once, and find out what became of it.
- Solves: when the answer of Gmail is lost, nobody knows whether the email left. Sending again could send it twice.

## 2. Responsibilities

1. Check the text that the user approved, and for a new email also the subject and that the user typed the address.
2. Let `ApprovalService` take the approval, then send through `ToolExecutor`.
3. After an unclear answer look for the mark of the email in the Sent folder.
4. Clear up a sending that was interrupted by a restart.

## 3. Key Methods

| Method | What it does |
|---|---|
| `approve()` | The whole way of the button **Approve and send**; returns the card with its result |
| `settle()` | Before a chat is shown: ends cards whose time is over and looks for interrupted sendings |
| `look()` | Asks Gmail for an email with the mark of this approval |

### Example

| Answer of Gmail | Found in the Sent folder | State |
|---|---|---|
| Accepted | not asked | `SENT` |
| Refused, such as no permission | not asked | `FAILED` |
| Not asked, because the user never typed this address | not asked | `FAILED` |
| Lost | yes | `SENT` |
| Lost | no, or Gmail does not answer | `UNKNOWN` |

## 4. Dependencies

- Uses: `ApprovalService`, `ToolExecutor`, `TypedAddresses`.
- Called by: `ApprovalController`, `ConversationService`.
- Collaborates with: `GmailConnector`, which writes and finds the mark.

## 5. Position in Workflow

- Called when: the user presses the button, or a chat is loaded.
- Gets data from: the page: the text that was on the screen, for a new email also the subject.
- Gives data to: `ApprovalService`: the result.

## 6. Important Notes

- Business rules: never sends a second time. `UNKNOWN` tells the user to look in Gmail.
- Design patterns: at-most-once sending; reconciliation.
- Things to be careful about: an interrupted sending is touched only after 60 seconds, because another process could still be sending. `running` keeps this process from clearing up its own work.

## 7. My Understanding

It is a courier who hands over a letter once. If the door closes before the receipt, the courier looks through the window instead of ringing with a second letter.
