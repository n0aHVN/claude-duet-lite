# 0013. Send a reply after approval, instead of creating a draft

Status: Accepted (2026-12-29). Extended by [ADR 0014](0014-send-a-new-email-to-a-typed-address.md): new emails to an address that the user typed.

## Context
Until now the app never sent email. CDL-24 planned a Gmail draft that the user sends from Gmail. The owner decided to build CDL-55 instead: the app sends the reply itself after approval, because opening Gmail to press Send is an extra step.

The app already has private data and untrusted text. Sending adds the third leg of the [lethal trifecta](../06-security.md#the-lethal-trifecta), a way to send data out.

## Decision
- One write tool, `gmail_send_reply`, with the decision `ASK`. Nothing is sent without an approval of the exact recipient, subject and text.
- **Only a reply, only to the sender** of an email that the user chose. Code takes the recipient from that email. Neither a model nor the text of an email can give one. No CC, BCC or attachments.
- The approval is bound to user, run, fingerprint of the exact content and expiry. A change needs a new approval.
- Sending is never retried automatically. An idempotency key stops a second sending after a restart. When the result is unclear, the app looks in the Sent mailbox and tells the user.
- Permission `gmail.send`: it can only send. `gmail.compose` would also read, change and delete drafts.
- Email is still never deleted. Sending at a set time stays an idea.

## Considered and not adopted
| Option | Why not |
|---|---|
| A Gmail draft (CDL-24) | Safer, because the user sees the text a second time, but it needs Gmail to finish. Kept as an idea |
| Any recipient | A misled model could propose an attacker's address |
| Sending without approval | One wrong or misled answer could not be taken back |

## Consequences
- A sent email cannot be taken back. The remaining risk is a user who approves without reading, so the card shows the recipient and the full text.
- The address a message claims to come from can be false, and a reply can go to a stranger who wrote first. The card shows the address, not only the name.
- The constitution changes to 3.0.0: "no email sending" is no longer a control.
- Hand tests send real email: use a test account or an email from yourself.
- The user connects Google again to give the new permission.
