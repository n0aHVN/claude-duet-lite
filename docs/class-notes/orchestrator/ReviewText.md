# ReviewText

[Back to the index](../README.md)

[ReviewText.java](../../../backend/src/main/java/com/claudeduet/orchestrator/ReviewText.java) · package-private (package `orchestrator`)

## 1. Purpose

- Exists to: write the report of a review from checked findings.
- Solves: a report written by a model would need a second check of its sources, and could choose a side.

## 2. Responsibilities

1. Write days, emails, calendar, disagreements, agreements and what is missing, in English or Vietnamese.
2. Show both sides of a disagreement with source and date, and leave the choice to the user.
3. Never say in a partial report that emails and calendar agree or that nothing disagrees.
4. Number the sources in the order in which the text names them.

## 3. Key Methods

| Method | What it does |
|---|---|
| `toString()` | The report |
| `sources()` | What each source number stands for |
| `disagreements()` | Each disagreement with its two source numbers, for the trace |
| `failure()` | The message when both workers failed |

### Example

```text
Emails and calendar disagree
- Time of "Alpha". Email from Lan, 28/12 09:10: Lan moves the Alpha meeting to 15:00 [1]
  Calendar, last changed 26/12 17:02: 04/01 14:00–15:00 [2]
  I did not choose; please check which one is right.
```

## 4. Dependencies

- Uses: `ReviewScope`, `WorkerResult`, `FindingPairs.Pair`, `ReadItems`.
- Called by: `ReviewOrchestrator`.
- Collaborates with: `Evidence`; the number in the text is the position of its row.

## 5. Position in Workflow

- Called when: the last step of a review.
- Gets data from: both worker results and the pairs.
- Gives data to: the reply, the evidence rows and the trace.

## 6. Important Notes

- Business rules: times come from the event itself, not from a sentence of the model.
- Design patterns: builder.
- Things to be careful about: Google also changes "last changed" for small things, so the report never says "moved on".

## 7. My Understanding

It is the secretary who writes the minutes: both opinions, who said them and when, and no opinion of its own.
