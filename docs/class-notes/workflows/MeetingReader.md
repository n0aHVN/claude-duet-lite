# MeetingReader

[Back to the index](../README.md)

[MeetingReader.java](../../../backend/src/main/java/com/claudeduet/workflows/MeetingReader.java) · `@Component` (package `workflows`)

## 1. Purpose

- Exists to: find the meetings that emails announce.
- Solves: the model reads language well but can make up a time. So code keeps a value only when its words stand in the text.

## 2. Responsibilities

1. Make one call with the prompt `meeting-reading/v2` for all emails.
2. Give the model a table of days, so that it does not count weekdays itself.
3. Check labels, dates and times, with one correction.
4. Drop values whose words are not in the email or in the user's message.
5. Count "today" and "tomorrow" in code, also in Vietnamese.

## 3. Key Methods

| Method | What it does |
|---|---|
| `read()` | The meetings; empty after two wrong answers |
| `found()` | Keeps, corrects or drops one meeting |
| `date()` | The day; "tomorrow" counts from the day of the email, or from now in a message of the user |

### Example

Email of Monday: "Alpha meeting tomorrow at 10:00 in Room 3"

```text
title Alpha meeting, date 2026-12-29, start 10:00, end unknown, location Room 3, change NEW
```

For a moved meeting it also gives the old day and time, if the email names them.

## 4. Dependencies

- Uses: `CheckedCall`, `PromptTemplate`, `EventRules`, `TitleWords`.
- Called by: `BriefWorkflow`, `EventWorkflow`.
- Collaborates with: `OwnEventReader`, which shares its word checks, and `MeetingProposals`, which decides what to do with them.

## 5. Position in Workflow

- Called when: the brief is ready, or the user asked for an event from one email.
- Gets data from: the opened emails, and for a request the question of the app and the answer of the user.
- Gives data to: `MeetingProposals`.

## 6. Important Notes

- Business rules: an unclear date or time stays unknown and is asked for. A time in another zone counts as unknown.
- Design patterns: structured output; grounding by code.
- Things to be careful about: a made-up title is replaced by the subject. Text of an email is data and is given as JSON.

## 7. My Understanding

A reader with a highlighter: what they cannot highlight in the email does not count.
