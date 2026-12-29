# Contract: a review

`ReviewOrchestrator.run(run, before, budget)` returns an `Outcome` as every other path.

## When
The policy engine selects `MULTI_AGENT` when the request has independent parts for **both** Gmail and Calendar, both workers exist and the
budget is large enough. Two parts for the same source go to the single agent.

## Order
1. `review-scope`: topic, periods, language. Defaults come from code.
2. Two briefs, two shares of the budget, both workers at the same time. Wait at most 60 s.
3. `review-pairs`, only when both workers have findings: which findings speak about the same meeting, and whether they agree.
4. Code writes the report and saves its sources.

## Report
```text
Days: emails 22/12–29/12, events 29/12–05/01 · Topic: Alpha

Emails
- Lan moves the Alpha meeting to 15:00 [1]

Calendar
- 04/01 14:00–15:00 "Alpha" [2]

Emails and calendar disagree
- Time of "Alpha". Email from Lan, 28/12 09:10: Lan moves the Alpha meeting to 15:00 [1]
  Calendar, last changed 26/12 17:02: 04/01 14:00–15:00 [2]
  I did not choose; please check which one is right.

Emails and calendar agree
- Place of "Alpha" [1] [2]

Missing or uncertain
- 28/12 had more emails than were read
```
Headings in Vietnamese or English. "Emails and calendar agree" and "Missing or uncertain" are left out
when empty. A partial report has no part about agreement. The section about disagreements is always there after a
comparison: when there is none it says that no disagreement was found **in what was read**. Without a comparison it says so instead.
An unknown date is written as "date not known".

## Ends
See the table in the [data model](../data-model.md#end-of-a-review). A worker that failed is named with a reason in plain words. Both failed:
an error without a report. An interrupted review stays open and is continued with the restart icon.
