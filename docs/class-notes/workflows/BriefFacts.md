# BriefFacts

[Back to the index](../README.md)

[BriefFacts.java](../../../backend/src/main/java/com/claudeduet/workflows/BriefFacts.java)

## 1. Purpose

- Exists to: work out everything about the day that needs no model.
- Solves: a model gets times and overlaps wrong too often, and a wrong meeting time is the worst error of a brief.

## 2. Responsibilities

1. Work out the periods: emails from 12:00 of the day before, meetings of the whole day.
2. Put meetings in order; mark clashes and those that are over.
3. Write meetings and emails as JSON for the model, with labels `M1`, `E1` instead of IDs.

## 3. Key Methods

| Method | What it does |
|---|---|
| `emails(), today()` | The two periods in the user's time zone |
| `meetings()` | Ordered meetings with clashes and "over" |
| `forModel()` | JSON for a prompt; at most 1,500 characters of an email |

### Example

```text
now 11:00
10:00–11:00 Alpha      → M1, over, clash with M2
10:30–?     Budget     → M2, clash with M1 (its end is unknown, so only its start counts)
11:00–12:00 Review     → M3, no clash: it starts when Alpha ends
```

## 4. Dependencies

- Uses: `KeptEmails.Ranking`.
- Called by: `BriefWorkflow`, `BriefText`, `EmailRanker`, `BriefWriter`.
- Collaborates with: `FoundEntries`, which makes the source lines from the same results.

## 5. Position in Workflow

- Called when: the stage `facts`.
- Gets data from: the results of `calendar_list_events` and `gmail_search_messages`.
- Gives data to: both model stages and the text.

## 6. Important Notes

- Business rules: whole days never clash and are never over. A missing end stays "unknown".
- Design patterns: plain functions without state, easy to test.
- Things to be careful about: `Mail.text` can be only the preview; then `opened` is false.

## 7. My Understanding

It is the assistant who lays out the calendar and the letters on the desk before anybody starts to write.
