# KeptEmail

[Back to the index](../README.md)

[KeptEmail.java](../../../backend/src/main/java/com/claudeduet/persistence/KeptEmail.java) · JPA entity (package `persistence`)

## 1. Purpose

- Exists to: keep one email that the app has read, with its priority.
- Solves: the same email is neither loaded nor ranked twice.

## 2. Responsibilities

1. Hold ID, thread, sender, subject and time of the email.
2. Hold preview and text, both already encrypted.
3. Hold the ranking: priority, reason, uncertain, suspicious, place of the words in the text, version of the rubric.

## 3. Key Methods

It has only a constructor and getters. Changes go through `KeptEmailRepository`.

### Example

| gmail_message_id | sender | encrypted_preview | encrypted_text | priority | rubric_version | expires_at |
|---|---|---|---|---|---|---|
| 18f2a | Lan | (bytes) | (bytes) | HIGH | 3fa9… | empty |
| 18f29 | Shop | (bytes) | empty | empty | empty | empty |

`18f29` was only seen in a search, so it has no text and no priority yet.

## 4. Dependencies

- Uses: the table `email`.
- Called by: `KeptEmails`.
- Collaborates with: `KeptEmailRepository`.

## 5. Position in Workflow

- Called when: an email is kept or looked up.
- Gets data from: `KeptEmails`, which encrypts first.
- Gives data to: `KeptEmails`, which decrypts.

## 6. Important Notes

- Business rules: one row per user and Gmail ID. The five main values of a ranking are all set or all empty; the database checks this.
- Design patterns: entity.
- Things to be careful about: `expiresAt` is always empty until CDL-54, so nothing is deleted by age.

## 7. My Understanding

It is the app's own copy of an email, locked with a key, with a sticker that says how much it matters.
