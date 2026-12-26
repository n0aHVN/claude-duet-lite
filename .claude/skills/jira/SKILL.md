---
name: jira
description: Jira for Claude Duet Lite. Use before starting any work to find the next task, when a task or ticket starts or finishes, and whenever scope, dates, priorities, specs or acceptance criteria change.
---

# Jira

Jira decides what to do next. `docs/backlog.md` defines what each ticket means.

## Commands
Run from the repository root. They need `JIRA_BASE_URL`, `JIRA_EMAIL` and `JIRA_API_TOKEN` in the
environment. Never print them or write them, or the site address, to a file in git.

```powershell
python .claude/skills/jira/jira.py next                    # what to do now
python .claude/skills/jira/jira.py show CDL-12             # one ticket with its subtasks
python .claude/skills/jira/jira.py move CDL-12 "In Progress"
python .claude/skills/jira/jira.py move 002-T014 Done
python .claude/skills/jira/jira.py tasks specs/002-prompts-routing/tasks.md CDL-12 T001-T019,T030
```

`tasks` compares a task list with the ticket's subtasks and only reports. Add `--apply` to write.
Subtasks of spec 001 are named `T031`; later specs add their number, such as `002-T014`.

## Before work
1. Run `next`. Take the first ticket that is In Progress, otherwise the first one that is ready.
2. If the user asks for something else, say which ticket it belongs to. If there is none, propose one.
3. If the ticket changes application code and has no spec, start with `/speckit-specify`. Then stop:
   the user runs `/speckit-clarify` before `/speckit-plan`.
4. Move the ticket to In Progress.

## After work
1. Mark the task `[X]` in `tasks.md` and move its subtask to Done.
2. Move a ticket to Done only when its subtasks are done and its criteria in `docs/backlog.md` are
   verified and ticked.

## When the plan changes
1. Run `show` for every ticket affected, including the ones that depend on it.
2. Change `docs/backlog.md` or the spec first, then Jira, in the same session.
3. Read Jira back and tell the user what changed.

If Jira cannot be reached, say so and stop choosing work from memory; ask the user how to go on.
