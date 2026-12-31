# WatchText

[Back to the index](../README.md)

[WatchText.java](../../../backend/src/main/java/com/claudeduet/watch/WatchText.java) · enum (package `watch`)

## 1. Purpose

- Exists to: write the messages of the watch in English or Vietnamese.
- Solves: headings, names and notices are the same every time and cost nothing.

## 2. Responsibilities

1. Build the urgent message, the hourly message and the notices.
2. Put each email on one line.
3. Choose the language.

## 3. Key Methods

| Method | What it does |
|---|---|
| `of()` | Vietnamese letters in the last typed message mean Vietnamese |
| `urgent() / hourly()` | The two messages about emails |
| `notWatched() / tooMany() / notJudged() / problem()` | Parts of a notice |

### Example

```text
Urgent: 1 new email needs you.
- Lan Tran, "Budget": Lan needs the signed budget today. [1]
```

## 4. Dependencies

- Uses: nothing.
- Called by: `EmailWatch`, `HourlyUpdate`, `AppMessages`.
- Collaborates with: `UpdateWriter`, which gives the sentences of an hourly message.

## 5. Position in Workflow

- Called when: a message is written.
- Gets data from: `Report` and the model.
- Gives data to: `AppMessages`.

## 6. Important Notes

- Business rules: a suspicious email is marked as such.
- Design patterns: enum with texts for each language.
- Things to be careful about: text of an email is put on one line, so that it cannot look like another line of the message.

## 7. My Understanding

It is the letter paper: everything is printed, only the sentence about an email is filled in.
