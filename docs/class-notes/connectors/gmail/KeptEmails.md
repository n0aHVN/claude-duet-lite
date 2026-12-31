# KeptEmails

[Back to the index](../../README.md)

[KeptEmails.java](../../../../backend/src/main/java/com/claudeduet/connectors/gmail/KeptEmails.java) · `@Component`

## 1. Purpose

- Exists to: give the rest of the app kept emails in plain text and store them encrypted.
- Solves: nobody else has to know about encryption or about the table.

## 2. Responsibilities

1. Find kept emails and decrypt them.
2. Keep a new email, or add the text to a kept one.
3. Save and return rankings for one version of the rubric.
4. Delete an email.

## 3. Key Methods

| Method | What it does |
|---|---|
| `find()` | Kept emails by ID; a row that cannot be decrypted is deleted and counts as unknown |
| `keep()` | Inserts, or adds the text; never removes a text |
| `rankings()` | Rankings made with the given rubric, or without a rubric: the latest ones |
| `rank()` | Saves a ranking |
| `delete()` | Deletes one email |

### Example

```text
keep(anna, Email[18f2a, preview "Hi, the meet…", text null])      after a search
keep(anna, Email[18f2a, preview …, text "Hi, the meeting moves…"]) after opening it: same row, now with text
rank(anna, "18f2a", Ranking[HIGH, "Meeting today moved"], "3fa9…")
rankings(anna, ["18f2a"], "3fa9…") → HIGH
rankings(anna, ["18f2a"], "77c0…") → nothing, because the rubric changed
```

## 4. Dependencies

- Uses: `KeptEmailRepository`, `TokenCipher`.
- Called by: `GmailConnector`; `EmailPriorities`, `EmailWatch` and `HourlyUpdate` use the rankings.
- Collaborates with: `KeptEmail`.

## 5. Position in Workflow

- Called when: Gmail is read, before details are loaded and after they were.
- Gets data from: the table `email`, or a message that was just read.
- Gives data to: `GmailConnector`.

## 6. Important Notes

- Business rules: an email without a date or thread is not kept. Another user's email is never returned.
- Design patterns: repository with encryption around it.
- Things to be careful about: it does not know whether the email still exists in Gmail; the connector must ask first. If two reads insert the same email at once, the second one loses and adds its text to the row.

## 7. My Understanding

It is a locked drawer: emails go in encrypted and come out readable, but it cannot tell whether the original is still there.
