---
name: testing
description: Testing and evaluation for Claude Duet Lite. Use when writing or fixing tests, checking a ticket's acceptance criteria, building evaluation cases, or updating the evaluation gateway.
---

# Testing

Test levels, dataset, graders and gateways: `docs/08-test-and-evaluation-plan.md`.

## What every feature needs
- Tests for the success path and the failure paths.
- One check per acceptance criterion of its `CDL-` ticket (`docs/backlog.md`).

## Levels
- Unit (JUnit 5, Mockito): policy, routing, schemas, limits, validators. No Spring context.
- Integration (Testcontainers, `TestcontainersConfiguration`): persistence, migrations, workflows.
- Google and the LLM are always faked in automated tests. Live checks are manual.
- Frontend: lint and build (see the `frontend-dev` skill).

## Failure cases to consider
Empty results, missing fields, duplicates, connector failure or timeout, bad tool arguments,
invalid model output, limit reached, permission denied, approval denied or expired,
prompt injection inside email or calendar text.

## Rules
- Synthetic data only: the repository is public. Use `example.com` addresses.
- Do not weaken, skip or delete a test to make the build pass; report the failure.
- Report what actually ran. A gateway is `PASS` only with configuration, a passing test and
  evidence; otherwise `FAIL` or `NOT EVALUATED`.

## Run (PowerShell, from `backend/`, Docker running)
```powershell
.\mvnw.cmd verify                       # everything
.\mvnw.cmd test "-Dtest=SomeClassTests" # one class
```
