# Claude Duet Lite

Project principles and controls (always apply):

@.specify/memory/constitution.md

## How work runs
- **Jira decides what to do.** Before starting work, or when asked what is next, check Jira with the
  `jira` skill. Never pick work from memory or from the dates in the documents.
- **Spec Kit for all development.** A ticket that changes application code needs a spec, plan and
  tasks made with the `/speckit-*` commands before the code. Never write those files by hand, and
  never skip a step without telling the user.
- **The user runs `/speckit-clarify`.** After `/speckit-specify`, stop and ask the user to run it. Never
  run it or answer its questions yourself, and do not start `/speckit-plan` before the user has done it.
- **When the plan changes** (scope, dates, priorities, specs, criteria), check the affected Jira
  tickets, then update `docs/backlog.md` or the spec first and Jira second, in the same session.
- Keep Jira status current as tasks start and finish.

## Where to look
- New to the project: read `docs/project-summary.md` first (overview, tech stack, folders).
- How to work: skills `jira`, `frontend-dev`, `backend-dev`, `testing`.
- Ticket definitions: `docs/backlog.md`; status and dates: Jira. Spec flow: `docs/spec-workflow.md`.
- Setup and run: `docs/09-runbook.md`.

## Secrets
Never read, print or edit `.env` files (`.env.example` is fine). Ask the user to do it.
