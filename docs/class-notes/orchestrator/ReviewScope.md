# ReviewScope

[Back to the index](../README.md)

[ReviewScope.java](../../../backend/src/main/java/com/claudeduet/orchestrator/ReviewScope.java) · `record` (package `orchestrator`)

## 1. Purpose

- Exists to: hold what a review is about: topic, days of the emails, days of the events and language.
- Solves: the model only reads words from the request. Which days are used in the end is a fixed rule in code.

## 2. Responsibilities

1. Check the values that the model read, and say what is wrong with them.
2. Fill in the last 7 days of emails and the next 7 days of events when the user named no days.
3. Write the briefs of both workers.

## 3. Key Methods

| Method | What it does |
|---|---|
| `errors()` | What is wrong with an answer of the model; empty when it can be used |
| `of()` | The scope, with the default days filled in |
| `emailBrief()`, `eventBrief()` | The task of each worker |

### Example

```text
now: 2026-12-29 10:00
"Compare my inbox and calendar"             → emails 22/12 10:00 – 29/12 10:00, events 29/12 10:00 – 05/01 10:00
"… the last 9 days and the next 9 days"     → emails 20/12 00:00 – 29/12 10:00, events 29/12 00:00 – 08/01 00:00
emails from 2027-01-02                      → error: there are no emails of the future
```

## 4. Dependencies

- Uses: `WorkerBrief`.
- Called by: `ScopeReader`, `ReviewOrchestrator`.
- Collaborates with: `ReviewText`, which shows the days and the topic.

## 5. Position in Workflow

- Called when: a review starts, before any email or event is read.
- Gets data from: the answer of the model in `ScopeReader`.
- Gives data to: both briefs and the first line of the report.

## 6. Important Notes

- Business rules: a day that the user names counts from 00:00 to its end, but emails end now. At most 366 days.
- Design patterns: value object, factory method.
- Things to be careful about: "the last 9 days" touches 10 dates, because the first day is counted as a whole and today is not over.

## 7. My Understanding

It is the order form of a review: what about, which days, which language. Empty fields get the usual values.
