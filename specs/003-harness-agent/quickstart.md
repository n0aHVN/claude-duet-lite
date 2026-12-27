# Quickstart: check conversation, agent, guardrails and resume

Docker Desktop must be running. Commands run in `backend/` unless stated otherwise.

## Automated
1. **Everything**: `.\mvnw.cmd verify` passes; in `frontend/`: `npm test`, `npm run lint`, `npm run build`.
2. **Real model with made-up mail** (needs the OpenRouter key):
   `.\mvnw.cmd test "-Dtest=LiveAgentTests" "-DexcludedGroups=" "-Dgroups=live"`
3. **Routing cases**: run the evaluation set as in [the runbook](../../docs/09-runbook.md) into a new folder and compare its
   route results with `baseline-solar`. No case that was right may be wrong now.

## By hand, with your own mailbox and calendar

| # | Do | Expect | Ticket |
|---|---|---|---|
| 1 | What is my latest email? | The newest received one, not one that you sent | CDL-52 |
| 2 | Who sent it? | The sender, with source and time of reading; path "From the conversation" | CDL-52 |
| 3 | Is there a newer one? | Gmail is read again | CDL-52 |
| 4 | What is my account name at the shop? | One question: email or calendar? Then answer "email" | CDL-52 |
| 5 | Load the page again, then ask on | The messages are still there | CDL-52 |
| 6 | Start a new conversation, then "Who sent it?" | The app asks what you mean | CDL-52 |
| 7 | What is my latest email? What does that email say? | The same email, opened, as source | CDL-15 |
| 8 | A question whose answer stands deep in one email | The answer with its source | CDL-15 |
| 9 | Why was my meeting … postponed? | Event and email as sources | CDL-15 |
| 10 | Ask 8 again and stop the backend while it works; start it, load the page | The question with a restart icon; nothing runs until you press it | CDL-31 |

Look at `span` after 2 (no `TOOL` row), after 8 (one row for each step and read), and at `run_step` after 10 (empty once the
answer is there). No row holds a subject, sender or text, except `evidence`.
