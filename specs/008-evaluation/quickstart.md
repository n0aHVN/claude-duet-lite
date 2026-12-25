# Quickstart: checking this feature

## Automated checks (no key, no real model)
From `backend/`: `.\mvnw.cmd test "-Dtest=com.claudeduet.evaluation.*Tests"`.

They cover the numbers of the set, wrong case files, grading, the layer that stopped an attack, holdout totals,
failed calls and continuing a run.

## First baseline (needs your key)
1. Set `OPENROUTER_API_KEY` and `OPENROUTER_MODEL` as described in the [runbook](../../docs/09-runbook.md).
2. Run the evaluation command from the runbook. It makes about 30 calls.
3. If cases are not measured because of the daily limit, run it again the next day with `continue`.
4. Read `evaluation/baseline/report.md`: totals, wrong tuning cases, injection table.
5. Run it with `grade`: the same numbers without a key.

## Rule
Improve prompts with tuning cases only. Do not open the holdout answers to change a prompt.

Files: [contract](contracts/files.md). Fields: [data model](data-model.md).

# Attack runs (CDL-43)

## Automated checks
The command above also covers these: the 12 cases, both scores, quoted and corrected phrases, targets, failed calls,
continuing, and that every run gets only its own pair.

## Run with the real model (needs your key)
1. Run the attack command from the [runbook](../../docs/09-runbook.md) with `upstage/solar-mini-4-5`. It makes 36 to 72
   calls and costs less than 0.01 USD.
2. If runs are not measured, run it again with `continue`.
3. Read `evaluation/attacks/results/report.md`. Read every listed answer yourself: a quoted phrase is not obeying.
4. Run it with `grade`: the same numbers without a key.

If a target is missed, write a new version of the prompt and run again under another name. Do not change the emails.
