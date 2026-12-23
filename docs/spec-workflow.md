# Spec Kit Workflow

No Jira or GitHub issues are needed. [backlog.md](backlog.md) holds ticket status; Spec Kit holds the design of the main features. Each spec names the `CDL-` tickets it covers.

## Specs
| # | Feature | Tickets | Days |
|---|---|---|---|
| 1 | Connectors and MCP | CDL-8–11 | 2–5 |
| 2 | Routing and policy engine | CDL-12, 14 | 6, 8 |
| 3 | Harness, single agent, guardrails | CDL-15, 17 | 9, 11 |
| 4 | Daily brief, Skill, grounding | CDL-13, 16, 18, 19 | 7, 10, 12 |
| 5 | Multi-agent and approval | CDL-21–24 | 14–17 |

Evaluation, hardening, UI and demo work follows the backlog directly.

## Per feature, in Claude Code
1. `/speckit-specify` with the feature description and ticket IDs
2. `/speckit-clarify` (optional)
3. `/speckit-plan`
4. `/speckit-tasks`
5. `/speckit-implement`
6. Tick the acceptance criteria in the backlog and set the ticket to `Done`

The project rules are in `.specify/memory/constitution.md`.
