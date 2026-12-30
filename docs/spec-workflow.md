# Spec Kit Workflow

Jira holds ticket status, dates and assignees. [backlog.md](backlog.md) holds ticket definitions and acceptance criteria. Spec Kit holds the design of the main features. Each spec names the `CDL-` tickets it covers.

## Specs
| # | Feature | Tickets | Dates |
|---|---|---|---|
| 1 | Connectors and MCP | CDL-8–11 | 23/12, 28/12–29/12 |
| 2 | Prompts, routing and policy engine | CDL-12, 14 | 25/12–27/12 |
| 3 | Conversation, harness, single agent, guardrails, resume | CDL-52, 15, 17, 31 | 28/12–03/01 |
| 4 | Daily brief, skills, kept email, grounding, scoring | CDL-13, 53, 16, 18, 19, 32, 33 | 26/12–06/01 |
| 5 | Approval: send a reply or a new email, email to event, event from a message, move an event | CDL-55, 56, 29, 58, 57 | 04/01–06/01 |
| 6 | Memory and multi-agent | CDL-21–23, 37 | 03/01–06/01 |
| 7 | Project documents (RAG), then upload | CDL-30, 39 | Idea, no date |
| 8 | Evaluation: dataset, failure injection, measurements | CDL-20, 25, 34, 43 | 27/12, 28/12, 09/01–10/01 |
| 9 | Operations, run screens, local deployment | CDL-26, 27, 35, 46 | 08/01–10/01 |
| 10 | A model for each kind of work | CDL-41 | 27/12 |
| 11 | Simple chat page | CDL-42 | 28/12–29/12 |
| 12 | Reliable model calls | CDL-45 | 28/12 |
| 13 | Simple lookup with one tool call | CDL-44 | 29/12 |
| 14 | Email watch and replies to app messages | CDL-47, 49 | 07/01–08/01, 11/01 |

Spec numbers are identifiers, not the build order. Jira has the current order.

Every ticket that changes application code has a spec. CDL-28, 36, 38 and 40 (demo, parallel sessions, grading, proposal and slides) write no application code and follow the backlog directly.

## Before starting
Check Jira for the next task with the `jira` skill: `python .claude/skills/jira/jira.py next`. Finish what is In Progress first, then take the first ticket that is ready.

## Per feature, in Claude Code
1. `/speckit-specify` with the feature description and ticket IDs
2. `/speckit-clarify`, required. **The project owner runs it** and answers the questions. Claude stops after step 1, says that the spec is ready, and neither runs this command nor answers for the owner
3. `/speckit-checklist` (optional, for example security)
4. `/speckit-plan`, only after the owner has finished step 2
5. `/speckit-tasks`, then add the tasks to Jira as subtasks of their ticket
6. `/speckit-implement` for one ticket at a time
7. `/speckit-converge` compares the code with the spec and adds what is missing
8. Tick the acceptance criteria in the backlog and move the ticket to **Done** in Jira

## Rules
- When the plan changes, check the affected Jira tickets. Update the backlog or spec first, then Jira, in the same session.
- Spec files are made with the commands above, never by hand, and before the code.
- The clarify step applies to every new spec from CDL-15 on, also when the spec looks complete.
- One spec can cover several tickets. A ticket is **Done** only when its own tasks and criteria are done.
- The commands work on the spec named in `.specify/feature.json`. Change it when going back to another spec: `specs/001-connectors-mcp` again from CDL-9.

The project rules are in `.specify/memory/constitution.md`.
