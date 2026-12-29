# 0014. Send a new email to an address that the user typed

Status: Accepted (2026-12-29). Extends [ADR 0013](0013-send-a-reply-after-approval.md).

## Context
ADR 0013 allows only a reply to the sender of a chosen email. The owner also needs to write to people who did not write first. This opens the way out of the app further, because the recipient is no longer given by an email in the mailbox. The [lethal trifecta](../06-security.md#the-lethal-trifecta) needs private data, untrusted content and a way out. An approval alone is a weak control, because people sometimes press a button without reading.

## Decision
- **The user types the address.** Code accepts it only when the full address stands in a chat message of the user in this conversation. A name alone leads to a question. An address from a model, an email, an event or an earlier answer of the app is refused.
- **No mailbox content in the text.** The model that writes a new email gets only the messages of the user, never emails, events or answers of the app. So an email of a stranger cannot influence the text, and the text cannot leak private data.
- **The same approval.** One card with the exact recipient, subject and text, one press, an expiry, one sending, no automatic retry. The card says that a new email will be sent to this address with this content. The owner decided against a second step to confirm the address.
- **One recipient.** No CC, BCC or attachments.
- A second write tool, `gmail_send_new`, with the decision `ASK`. The permission `gmail.send` is enough.

## Considered and not adopted
| Option | Why not |
|---|---|
| Approval without the two rules in code | One press without reading would be the only protection |
| Let the app look up the address of a name | A stranger can write with a known name, and the app would offer the wrong address. Can be decided later |
| Let the email contain facts from the mailbox | Private data, untrusted text and a free recipient would come together. Can be decided later |
| A list of approved recipients | More to build and to keep; every email is approved anyway |

## Consequences
- "Email Lan a summary of the Alpha email" is not possible yet. The user can paste words into the chat or type them on the card.
- The remaining risks are a mistyped address and text that the user copied from somebody else. The card shows both.
- The constitution changes to 4.0.0, because a control that must not be cut is redefined.
- Built as CDL-56 right after CDL-55, with the same card and the same protection against a second sending.
