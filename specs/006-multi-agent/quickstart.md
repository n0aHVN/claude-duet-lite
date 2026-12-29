# Quickstart: check a review

## Automated checks
`.\mvnw.cmd verify` in `backend/`; `npm test`, `npm run lint` and `npm run build` in `frontend/`. No key is needed.

## With a real model and made-up data (needs your key, once)

| Check | Expected |
|---|---|
| 5 reviews with two workers and with the single agent | At least 70% finish and name the prepared disagreement; the table is in the test plan next to the prediction |
| The labelled routing cases | Requests for a review and similar ones go the right way; no other route got worse |

## By hand in the chat, with your own Google account
Prepare: an event "Alpha test" next week at 14:00, and an email to yourself from another address: "The Alpha test meeting moves to 15:00".

| # | Do | Expected |
|---|---|---|
| 1 | "Review Alpha: go through my emails, separately go through my calendar, and compare both" | A report with both times, both sources and both dates; it does not choose. Path: Multi-agent, two lines about the helpers |
| 2 | Open the source of the email | Exactly the passage |
| 3 | "What does that email say?" | The app opens that email; no helper lines |
| 4 | "Analyze my inbox and calendar separately, then compare them" | One week, the days are named, days with more than 10 emails are named |
| 5 | Load the page again | The helper lines are still there |
| 6 | Ask 4 again, stop the backend after about 5 seconds, start it, load the page, click the restart icon | The review is finished |

Contracts: [worker](contracts/worker.md), [review](contracts/review.md), [REST](contracts/rest-api.md).
