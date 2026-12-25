# Quickstart: checking this feature

## Automated checks (no key, no real model)
From `backend/`, with Docker running: `.\mvnw.cmd verify`.

## The free baseline is unchanged (no key)
Run the evaluation command of the [runbook](../../docs/09-runbook.md) with `grade`. Expected: the same numbers as before, with
one model line per task.

## Compare with Solar (needs your key and credit, under 0.05 USD)
1. Run the evaluation with the run name `solar` and `upstage/solar-mini-4-5` as default model, so that all three tasks use it.
2. Expected: `evaluation/baseline-solar/report.md` names Solar for every task; `evaluation/baseline/` is unchanged.
3. Cases without a result: run again with `continue solar`.
4. Put the numbers of both reports in one table in the [test plan](../../docs/08-test-and-evaluation-plan.md).

## In the app (needs sign-in)
Send one request as described in [spec 002](../002-prompts-routing/quickstart.md). The `MODEL_CALL` span of the run names Solar.

Settings and command: [contract](contracts/settings-and-command.md). Fields: [data model](data-model.md).
