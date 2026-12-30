# TitleWords

[Back to the index](../README.md)

[TitleWords.java](../../../backend/src/main/java/com/claudeduet/common/TitleWords.java) · final class, static methods (package `common`)

## 1. Purpose

- Exists to: give the words of a meeting title that say which meeting it is.
- Solves: "Alpha meeting" and "Beta meeting" share a word, but are two meetings.

## 2. Responsibilities

1. Split a text into words in small letters.
2. Leave out words that many titles share, single letters and numbers.

## 3. Key Methods

| Method | What it does |
|---|---|
| `all()` | Every word of a text |
| `of()` | Only the words that identify a meeting |

### Example

| Title | `of()` |
|---|---|
| "Alpha weekly meeting" | `alpha` |
| "Họp nhóm Sen" | `sen` |
| "Weekly review" | empty |

## 4. Dependencies

- Uses: nothing.
- Called by: `SameMeeting`, `MeetingReader`, `FindingPairs`.
- Collaborates with: none.

## 5. Position in Workflow

- Called when: two titles are compared, or a title is looked for in an email.
- Gets data from: the caller: a title or a text.
- Gives data to: the caller: words.

## 6. Important Notes

- Business rules: a common word such as "meeting" or "họp" never makes two titles the same.
- Design patterns: pure function.
- Things to be careful about: the result can be empty, so two titles like "Weekly review" are the same only when they are equal.

## 7. My Understanding

It takes the filler out of a title, as people do when they say "the Alpha one".
