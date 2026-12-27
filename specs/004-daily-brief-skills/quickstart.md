# Quickstart: checking this feature

## Automated checks (no key, no real model)
From `backend/`, with Docker running: `.\mvnw.cmd verify`.

They cover the Skill's form, every mistake that must stop the start, the order of the records, refused files and
invalid choices.

## Trigger cases (needs your key)
1. Set `OPENROUTER_API_KEY` and `OPENROUTER_MODEL` as described in the [runbook](../../docs/09-runbook.md).
2. Run the trigger command from the runbook. It makes 20 model calls.
3. Expected in `evaluation/skill-triggers/report.log`: at least 9 of 10 right in each group, and one line per wrong
   choice.
4. If it is lower, change the Skill's description, not the cases.

## Reading the Skill
Read `backend/src/main/resources/skills/morning-brief/SKILL.md` as if you had to write the brief by hand. Every step
should be clear without asking.

Rules: [skill format](contracts/skill-format.md). Records: [data model](data-model.md).

---

# Extension (CDL-53, 16, 33, 18, 19)

## Automated checks
`.\mvnw.cmd verify` in `backend/`; `npm test`, `npm run lint` and `npm run build` in `frontend/`. No key is needed.

## With a real model and made-up data (needs your key, once each)

| Check | Expected |
|---|---|
| Ranking of 10 emails | At least 7 right, and the one that only says "URGENT" is not high |
| Skill choice | At least 7 of 10 right for each Skill; the report shows which were confused |
| 5 meeting questions with and without the Skill | The difference is written down |

## By hand in the chat, with your own Google account

| # | Do | Expected |
|---|---|---|
| 1 | "Prepare my daily brief" | Meetings of today in order, emails with reasons, next actions, each with a source number, within 60 seconds; write the time down |
| 2 | The same again | Faster; the ranking is the same |
| 3 | "What does the first email say?" | The app opens that email |
| 4 | "Which emails are urgent?" | Emails only, with the same ranking |
| 5 | Open a source below an answer | Sender, subject, time, exactly the passage, link to Gmail |
| 6 | Move that email to the trash in Gmail and open the source again | A message that the email is gone |

Contracts: [daily brief](contracts/daily-brief.md), [opening a source](contracts/open-source.md).
