# Quickstart: checking this feature

## Automated checks (no key, no real model)
From `backend/`, with Docker running: `.\mvnw.cmd verify`.

## Five samples (CDL-12, needs your key)
1. Set `OPENROUTER_API_KEY` and `OPENROUTER_MODEL` as described in the [runbook](../../docs/09-runbook.md).
2. Run the sample command from the runbook.
3. Expected in `evaluation/prompt-v1/`: five files in `outputs/` and `validator.log` ending with
   `5 of 5 outputs valid`.
4. Read every `MISMATCH` line. Fix the prompt and run again; never edit an output by hand.
5. Run the command again with `check`: same result without a key.

## Routing by hand (CDL-14, needs your key and sign-in)

| Request | Expected `selectedPattern` |
|---|---|
| Prepare my daily brief | `WORKFLOW` |
| Why was the Project Alpha meeting moved? | `SINGLE_AGENT` |
| List my meetings tomorrow | `DIRECT_TOOL` |
| Check the thing | `CLARIFY`, with a specific question |
| Prepare my daily brief and tell me why Alpha was moved | `CLARIFY`, asking which one first |
| Send Lan an email saying yes | `DENY` |

`MULTI_AGENT` is covered by automated tests until the workers exist (CDL-21, CDL-22).

Contracts: [email](contracts/email-analysis.md), [request](contracts/request-analysis.md), [REST](contracts/rest-api.md).
Tables: [data model](data-model.md).
