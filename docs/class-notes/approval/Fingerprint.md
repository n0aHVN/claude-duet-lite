# Fingerprint

[Back to the index](../README.md)

[Fingerprint.java](../../../backend/src/main/java/com/claudeduet/approval/Fingerprint.java) · final class (package `approval`)

## 1. Purpose

- Exists to: turn everything that was approved into one short value.
- Solves: if any part of the email changes after the approval, sending must fail.

## 2. Responsibilities

1. Hash user, run, tool, answered email, recipient, subject and text.

## 3. Key Methods

| Method | What it does |
|---|---|
| `of()` | Returns the SHA-256 value of an email as text |
| `ofEvent()` | The same for one event of a card: title, times, zone, place, description and its position; without a source email that part is empty |
| `ofMove()` | The same for a moved event: its ID, version, new start and end |
| `ofCard()` | One value for all ticked events of a card, in their order |

### Example

```text
of(user, run, "gmail_send_reply", "18f2a", "lan@example.com", "Re: Alpha", "I can join.")   → 5c1e…
of(user, run, "gmail_send_reply", "18f2a", "lan@example.com", "Re: Alpha", "I can join!")   → 9b07…
```

## 4. Dependencies

- Uses: the hash function of Java.
- Called by: `ApprovalService`, `ToolExecutor`, for events as well as emails.
- Collaborates with: `Approval`, which stores the value.

## 5. Position in Workflow

- Called when: a card is saved, approved, and once more just before the sending.
- Gets data from: the exact content.
- Gives data to: the comparison in `ToolExecutor`.

## 6. Important Notes

- Business rules: every part counts.
- Design patterns: value fingerprint.
- Things to be careful about: each part is written with its length, so moving a letter from the subject to the text gives another value.

## 7. My Understanding

It is the seal on the envelope: one changed letter, and the seal no longer fits.
