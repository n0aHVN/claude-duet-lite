# 0003. When to use Workflow, Single Agent or Multi-agent

Status: Accepted (2026-12-23)

## Context
More agents add cost, latency and failure modes.

## Decision
- Known, repeatable task → registered Workflow.
- Next step depends on observations → one bounded agent.
- At least two independent subtasks, workers available and budget allows → two fixed workers with a static orchestrator. No recursive delegation.

## Consequences
The simplest suitable path is the default. Multi-agent must be compared with a baseline before it is recommended.
