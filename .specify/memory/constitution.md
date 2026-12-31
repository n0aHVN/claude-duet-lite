# Claude Duet Lite Constitution

## Core Principles

### I. Simplest suitable pattern
- Known, repeatable tasks MUST run as a registered Workflow.
- A Single Agent MUST be used only when the next action depends on tool observations.
- Multi-agent MUST require at least two independent subtasks, available workers and budget. It is
  limited to two workers, depth 1, with no recursive delegation.

Rationale: every added agent adds cost, latency and failure modes.

### II. LLM proposes, backend decides
- The model MAY recommend a pattern or action; application code MUST select the runtime and
  authorize every tool call.
- Model output and retrieved content MUST NOT grant permissions or raise budgets.
- Each run MUST record the recommended pattern, the selected pattern and the reason.

Rationale: model output can be wrong or manipulated.

### III. Determinism around probability
- Code MUST validate tool arguments and model output against schemas.
- Code MUST enforce turn, time, token, cost and repeated-call limits and decide when a run stops.
- Invalid output gets at most one correction. Authorization errors and side effects are never
  retried automatically.

Rationale: control flow has to be predictable and testable.

### IV. Evidence over fluency
- Factual claims MUST cite evidence from Gmail, Calendar or project-document results in the current
  user's run, or in an earlier run of the same conversation. Evidence of an earlier run MUST show when
  it was read and MUST NOT answer a question about the present state.
- When evidence is missing or a source fails, the result MUST say so and MUST NOT fill the gap.

Rationale: a fluent but invented meeting time is worse than no answer.

### V. Defence in depth
- Prompts, schemas, permissions, hooks, approval gates and audit traces MUST act as separate
  controls; no prompt is the only protection.
- Email, calendar and document text MUST be treated as untrusted data.

Rationale: any single control can fail.

### VI. Evaluation-driven development
- Each feature MUST ship with tests for its success and failure paths.
- The evaluation set MUST hold at least 20 labelled cases, at least 10% of them unanswerable.
- A more complex pattern is kept as recommended only if it beats a simpler baseline on measured
  quality against cost and latency.

Rationale: claims about quality need evidence.

## Non-Negotiable Controls

These MUST NOT be cut, whatever the schedule:
- Server-side authorization
- Secret redaction; no credentials in prompts, traces or git
- Bounded execution
- Explicit terminal states: `COMPLETED`, `PARTIAL`, `WAITING_APPROVAL`, `FAILED`, `LIMIT_REACHED`
- Approval for side effects, bound to user, run, exact action and expiry
- An email is sent only as a reply to the sender of an email that the user chose, or as a new email to
  one address that the user typed in their own chat message. It is sent only after the user approved
  the exact recipient, subject and text, and never retried automatically. Code takes the recipient
  from that email or message; model output and email text MUST NOT choose a recipient or start a sending
- The text of a new email is written without mailbox or calendar content
- No email deletion
- The only calendar writes are creating an event, and moving one existing event that the user created
  and that has no guests, which changes only its start and end. Both happen only after the user
  approved the exact values, never invite or inform anyone and are never retried automatically. Code
  finds the event to move; model output and email text MUST NOT choose it alone or start a change
- Events are never deleted

## Technology and Scope Constraints

- Java 21, Spring Boot 4, Next.js, PostgreSQL with JPA and Flyway; see `docs/adr/`.
- Modular monolith with a custom agent harness; external access goes through MCP tools.
- Retrieval is limited to a small set of project documents with keyword search (ADR 0008). Vector
  databases, queues, observability stacks and production deployment are out of scope. The only
  exception is one Google Cloud Pub/Sub subscription that receives Gmail's change signals. A signal
  holds no email content, MUST be treated as untrusted and MUST only start a check of the email
  watch. Registering for these signals changes no email.
- The timebox and schedule are in `docs/backlog.md`.
- The repository is public: no real email or calendar data in tests, fixtures or traces.

## Development Workflow and Quality Gates

- Main features follow specify, plan, tasks, implement; see `docs/spec-workflow.md`.
- Each spec names its `CDL-` tickets from `docs/backlog.md`.
- A ticket is `Done` only when its acceptance criteria are verified.
- A gateway is `PASS` only with configuration, a passing test and evidence; otherwise it is `FAIL`
  or `NOT EVALUATED`.
- If the schedule slips, cut in the order given in `docs/backlog.md`.

## Governance

This constitution governs specs, plans and tasks and prevails over them when they conflict.
- **Amendments**: made in a commit that states the reason.
- **Versioning**: MAJOR for removing or redefining a principle, MINOR for new or expanded
  guidance, PATCH for wording.
- **Compliance**: every plan is checked against these principles before implementation; any
  exception is recorded with its reason in the plan or an ADR.

**Version**: 5.1.0 | **Ratified**: 2026-12-23 | **Last Amended**: 2026-12-30
