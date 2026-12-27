# KeptEmailRepository

[Back to the index](../README.md)

[KeptEmailRepository.java](../../../backend/src/main/java/com/claudeduet/persistence/KeptEmailRepository.java) · Spring Data repository (package `persistence`)

## 1. Purpose

- Exists to: read, change and delete kept emails.
- Solves: several reads can change the same row at once, so each change is one SQL statement.

## 2. Responsibilities

1. Find rows by user and Gmail ID.
2. Add a text or a ranking.
3. Delete one email or all emails of a user.

## 3. Key Methods

| Method | What it does |
|---|---|
| `findByUserIdAndGmailMessageIdIn()` | The kept ones of the given IDs |
| `setText()`, `setRanking()` | Change one row; return 0 when there is none |
| `deleteOne()`, `deleteAllOf()` | Delete one email, or all of a user |

### Example

```text
setText(anna, "18f2a", bytes, false) → 1   the row exists and now has a text
setText(anna, "zzz",   bytes, false) → 0   not kept, so the caller inserts it
```

## 4. Dependencies

- Uses: `KeptEmail`.
- Called by: `KeptEmails`, `GoogleConnectionService`.
- Collaborates with: PostgreSQL.

## 5. Position in Workflow

- Called when: Gmail was read, an email was ranked, or Google is disconnected.
- Gets data from: the table `email`.
- Gives data to: `KeptEmails`.

## 6. Important Notes

- Business rules: every method names the user, because a Gmail ID is unique only within one mailbox.
- Design patterns: repository.
- Things to be careful about: the changing methods do not update entities that were read before.

## 7. My Understanding

It is the only door to the table, and it always asks whose email it is.
