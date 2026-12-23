# Claude Duet Lite Constitution

## Core Principles

### I. Simplest suitable pattern
Known, repeatable tasks use a Workflow. A Single Agent is used when the next action depends on observations. Multi-agent is used only for independent subtasks that justify parallel execution.

### II. LLM proposes, backend decides
The model may recommend; application code selects the runtime and authorizes every tool call. Model output never grants permissions.

### III. Determinism around probability
Code validates schemas, enforces limits, verifies evidence and decides when execution stops.

### IV. Evidence over fluency
Factual claims trace to Gmail or Calendar tool results. The system abstains when evidence is missing.

### V. Defence in depth
Prompts, schemas, permissions, hooks, approval gates and audit traces are separate controls.

### VI. Evaluation-driven development
Establish a baseline, test representative and unanswerable cases, and compare quality, cost and latency before keeping a more complex pattern.

## Non-negotiable controls
Never cut, whatever the schedule: server-side authorization, secret redaction, bounded execution, explicit failure states and approval checks for side effects.

## Constraints and workflow
- About 40 focused hours; follow the cut line in `docs/project-brief.md` section 8.1.
- Stack and deviations: `docs/adr/`.
- Each spec names its `CDL-` tickets from `docs/backlog.md`; see `docs/spec-workflow.md`.
- A control counts as `PASS` only with a passing test and evidence.

## Governance
This constitution governs specs, plans and tasks. Changes are made in a commit that states the reason.

**Version**: 1.0.0 | **Ratified**: 2026-12-23 | **Last Amended**: 2026-12-23
