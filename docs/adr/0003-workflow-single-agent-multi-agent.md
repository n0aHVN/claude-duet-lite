# 0003. When to use Workflow, Single Agent or Multi-agent

Status: Accepted (2026-12-23)

## Context
More agents add cost, latency and failure modes.

## Decision
- Known, repeatable task → registered Workflow.
- Next step depends on observations → one bounded agent.
- At least two independent subtasks, workers available and budget allows → two fixed workers with a static orchestrator. No recursive delegation.

## Autonomy of each pattern
Levels: L0 the person does the work, L1 code decides the path, L2 an agent chooses its next step and a person approves risky actions, L3 an agent finishes the work alone in a sandbox, L4 it runs in the background.

| Pattern | Level | Who decides the next step |
|---|---|---|
| Question to the user (`CLARIFY`), refusal (`DENY`) | L0 | The user |
| Answer from the conversation ([ADR 0010](0010-conversation-first.md)) | L1 | Code: no read |
| Direct tool | L1 | Code: one read |
| Workflow, such as the daily brief | L1 | Code: fixed stages |
| Single agent, such as a meeting investigation | L2 | The agent, inside the limits and permissions set by code |
| Multi-agent | L2 | Code splits the work between two fixed workers; each worker chooses its own reads |

No pattern is above L2, because every write needs the user's approval. An agent is worth its cost for a meeting investigation, because what to read next depends on what was found. The daily brief always takes the same steps, so a workflow does it more cheaply and predictably.

## Why routing comes before an orchestrator
- Most requests need one path. A router costs one model call; an orchestrator adds a call per worker and one to combine the results.
- Fixed rules check the router's answer, so it can be tested with labelled cases and no model.
- The router can stop early with a question or a refusal, before any tool or worker starts.
- The orchestrator is one of the paths the router can select. It starts only with two or more independent subtasks, a worker for each and enough budget.

## Consequences
The simplest suitable path is the default. Multi-agent must be compared with a baseline before it is recommended.
