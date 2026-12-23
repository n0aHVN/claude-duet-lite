# Spec Kit Workflow

Jira holds ticket status, dates and assignees. [backlog.md](backlog.md) holds ticket definitions and acceptance criteria. Spec Kit holds the design of the main features. Each spec names the `CDL-` tickets it covers.

## Specs
| # | Feature | Tickets | Dates |
|---|---|---|---|
| 1 | Connectors and MCP | CDL-8–11 | 23/12, 28/12–29/12 |
| 2 | Prompts, routing and policy engine | CDL-12, 14 | 25/12–27/12 |
| 3 | Harness, single agent, guardrails, resume | CDL-15, 17, 31 | 30/12–03/01 |
| 4 | Daily brief, skills, grounding, scoring | CDL-13, 16, 18, 19, 32, 33 | 26/12–06/01 |
| 5 | Approval and email to event | CDL-24, 29 | 03/01–04/01 |
| 6 | Memory and multi-agent | CDL-21–23, 37 | 04/01–06/01 |
| 7 | Project documents (RAG), then upload | CDL-30, 39 | 07/01–11/01 |

Spec numbers are identifiers, not the build order. CDL-12 comes before the rest of spec 1.

Evaluation, operations, hardening, UI and demo work follows the backlog directly.

## Per feature, in Claude Code
1. `/speckit-specify` with the feature description and ticket IDs
2. `/speckit-clarify` (optional)
3. `/speckit-plan`
4. `/speckit-tasks`
5. `/speckit-implement`
6. Tick the acceptance criteria in the backlog and move the ticket to **Done** in Jira

The project rules are in `.specify/memory/constitution.md`.
