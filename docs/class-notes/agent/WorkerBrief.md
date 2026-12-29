# WorkerBrief

[Back to the index](../README.md)

[WorkerBrief.java](../../../backend/src/main/java/com/claudeduet/agent/WorkerBrief.java) · record (package `agent`)

## 1. Purpose

- Exists to: be the written task of one worker.
- Solves: a worker that sees only its task needs a task that is complete.

## 2. Responsibilities

1. Hold the seven parts: goal, scope, input, tools, output, budget and stop rule.
2. Name the first reads, so that code and not a model decides which days are read.
3. Write itself as text for the prompt.
4. Create the share of the budget that belongs to it.

## 3. Key Methods

| Method | What it does |
|---|---|
| `forEmails()` | The task of the Email Worker for a topic or for all topics |
| `forEvents()` | The task of the Calendar Worker. Every day is listed, also for a topic, because the tool cannot search |
| `describe()` | The task as text for the model |
| `share()` | Its part of the budget of the run |

### Example

```text
forEmails(null, 22/12 10:00, 29/12 10:00, "en")
input: 29/12 00:00–10:00, 28/12, 27/12 … 23/12, 22/12 10:00–24:00   8 searches, 10 emails each
forEmails("Alpha", …)
input: one search for "Alpha" over the whole period, 20 emails
forEvents("Alpha", 29/12 10:00, 05/01 10:00, "en")
input: 29/12 10:00–24:00, 30/12, 31/12 … 05/01 00:00–10:00          8 lists, 20 events each, 50 in all
```

## 4. Dependencies

- Uses: `ToolPolicy.Caller`, `RunBudget`.
- Called by: `ReviewScope`, tests.
- Collaborates with: `Worker`, which carries it out.

## 5. Position in Workflow

- Called when: a review starts.
- Gets data from: the topic and the period, which code has checked.
- Gives data to: `Worker`.

## 6. Important Notes

- Business rules: at most 10 findings for emails and 30 for events (`maxFindings()`), because an event that is left out cannot be compared. every part is written by code. The topic is a word of the user and is marked as data.
- Design patterns: value object, factory method.
- Things to be careful about: a period of 7 days until now touches 8 dates, because the first and the last one are only partly in it.

## 7. My Understanding

It is the job sheet that a craftsman gets: what to do, where, with which tools, until when, and when to stop.
