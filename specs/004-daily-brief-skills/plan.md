# Implementation Plan: Daily Brief Skills

**Branch**: `004-daily-brief-skills` (spec name; work is on `main`) | **Date**: 2026-12-24 | **Spec**: [spec.md](./spec.md)

## Summary

A Skill is a folder of text files inside the app. At the start the app reads and checks each folder and keeps
only names and descriptions at hand. For a run, a workflow names its Skill or the model chooses one; code
checks the choice, then loads the main text, and extra files only on request. Every step becomes a `span`.

This plan covers CDL-13. The tickets that join later get their own plan section.

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot 4.2.1 (existing), SnakeYAML (already part of Spring Boot), the checked model
call of spec 002. No new dependency.

**Storage**: Skill files on the classpath; records in the existing `span` table; no migration

**Testing**: JUnit, Testcontainers for the records, a fake model; the trigger cases also run once with a real model

**Target Platform**: local Windows PC, loopback only

**Project Type**: web application (backend only in this feature)

**Performance Goals**: no model call when a workflow names its Skill; otherwise one, or two after a correction

**Constraints**: main text under 500 lines; no Skill, request or email text in records; public repository

**Scale/Scope**: one Skill with two extra files; a second one comes in CDL-33

## Constitution Check

Checked before research and again after design: **pass, no exceptions**.

| Principle | How the design meets it |
|---|---|
| I. Simplest pattern | A workflow names its Skill directly; the model chooses only when no workflow does |
| II. Backend decides | The model proposes a name; code accepts only a found Skill; the tool list grants nothing |
| III. Determinism | Skills are checked at the start; one correction; fixed order of steps |
| IV. Evidence | The Skill demands a source per item and names missing sources |
| V. Defence in depth | The Skill's rules are guidance only; permissions stay in code |
| VI. Evaluation | Failure tests and 20 labelled trigger cases |
| Non-negotiables | Nothing is written to Gmail or Calendar; no text or key is recorded |

## Project Structure

### Documentation (this feature)

```text
specs/004-daily-brief-skills/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── checklists/requirements.md
├── contracts/skill-format.md
└── tasks.md            # created by /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/main/java/com/claudeduet/
├── skills/        # new: find, check, choose, load and record Skills
├── routing/       # a registered workflow can name its Skill
└── evaluation/    # runner for the trigger cases
backend/src/main/resources/
├── skills/morning-brief/              # SKILL.md and references/
└── prompts/skill-selection/v1/
backend/src/test/java/com/claudeduet/  # same packages
evaluation/skill-triggers/             # labelled requests and the report
```

**Structure Decision**: a new package `skills`, because finding and loading text is neither tool execution
(`harness`) nor routing. It uses `llm`, `persistence` and nothing else.

## Delivery order

| Ticket | Delivers | Date |
|---|---|---|
| CDL-13 | Skill, library, choice, records, trigger cases | 26/12 |
| CDL-53, 16, 33, 18, 19 | See [the extension](#extension-the-brief-its-sources-and-the-second-skill) below | 28/12–30/12 |
| CDL-32 | Added to this spec before it starts | later |

## Risks

- The trigger result depends on the chosen model. The report names the model, and CDL-33 measures again.
- The Skill text cannot be tried on real data before CDL-9 to CDL-11 and CDL-16. It may need changes then.

## Complexity Tracking

None.

---

# Extension: the brief, its sources and the second Skill

**Date**: 2026-12-27 | **Tickets**: CDL-53, CDL-16, CDL-33, CDL-18, CDL-19 | **Decision**: [ADR 0011](../../docs/adr/0011-keep-email-text.md)

## Summary

The Gmail connector keeps what it has read in a table `email`. The daily brief is a fixed workflow in code with five stages;
two of them ask the model once each. The same workflow without the calendar answers "Which emails are urgent?". An answer from
opened emails must copy the words that support it; code finds them in the text and saves only their position, so that a source
can be opened at exactly this passage. The agent can follow a Skill, and a second Skill explains what happened to one meeting.

## Technical Context

**Language/Version**: Java 21; TypeScript for the page

**Primary Dependencies**: only what exists: Spring Boot 4, the Gmail client, the checked model call. No new dependency.

**Storage**: PostgreSQL. `V6__email.sql` (CDL-53) and `V7__evidence_passage.sql` (CDL-18). `run_step` of CDL-31 becomes `V8`.

**Testing**: JUnit with a fake Gmail and a fake model, Testcontainers, Node's test runner. One run with a real model and made-up
data for ranking and Skill choice; one hand test in the chat.

**Performance Goals**: a usual brief within 60 seconds; at most two model calls without corrections

**Constraints**: the limits of a run stay as they are (20 steps, 50,000 tokens, 0.02 USD, 140 s). The model gets at most 1,500
characters of each email, so 20 emails need about 15,000 tokens.

**Scale/Scope**: one user; at most 20 emails and 20 events per brief

No open questions: the owner answered them in the clarification session.

## Constitution Check

Checked before research and again after design: **pass, no exceptions**.

| Principle | How the design meets it |
|---|---|
| I. Simplest pattern | The brief is a registered workflow, not an agent. Questions about one meeting stay with the one agent |
| II. Backend decides | Code reads, orders, finds clashes and stops. A Skill gives text, never a tool or a higher limit |
| III. Determinism | Every stage has a check and one correction at most; the first failed stage ends the run |
| IV. Evidence | Every item names a source of this run; quoted words must occur in the email; a missing source is named |
| V. Defence in depth | Reads go through the tool policy and are recorded; email text is data; kept text is encrypted |
| VI. Evaluation | Tests of every failure path, 10 ranking cases, at least 20 Skill cases for each result with a real model |
| Non-negotiables | Reads only. Records hold counts and IDs, no content. Test data is made up |

## Source Code

```text
backend/src/main/java/com/claudeduet/
├── persistence/        new: KeptEmail, EvidencePassage and their repositories
├── connectors/gmail/   new: KeptEmails; changed: GmailConnector
├── security/           changed: disconnecting deletes the kept emails
├── workflows/          new: BriefWorkflow, BriefFacts, EmailRanker, BriefWriter, BriefText
├── grounding/          new: Passages
├── harness/            changed: AgentLoop (Skill, quotes), Outcome (passages)
├── mcp/                changed: ToolExecutor (one read for the owner of an ended run)
├── routing/            changed: WorkflowRegistry, RunService, RequestAnalyzer
├── evaluation/         changed: SkillTriggers (two Skills); new: PriorityCases
└── api/                new: SourceController; changed: RunController
backend/src/main/resources/
├── db/migration/       V6__email.sql, V7__evidence_passage.sql
├── prompts/            email-ranking/v1, brief-writing/v1, agent-step/v2, agent-answer/v2, request-analysis/v4
└── skills/             morning-brief (version 2), meeting-investigation
frontend/               Chat.tsx and lib/: a list of sources that open
evaluation/             skill-triggers/ (both Skills), email-priority/
docs/diagrams/          the workflow with its stages, checks and exits
```

**Structure Decision**: `workflows` holds fixed sequences; it uses `mcp`, `skills`, `llm` and `grounding`, and nothing uses it but
`routing`. Whether a text comes from the table or from Gmail is known only to `connectors/gmail`.

## Delivery order

| Ticket | Delivers | Works without the next one |
|---|---|---|
| CDL-53 | Kept email | Everything as before, with fewer requests to Google |
| CDL-16 | The daily brief | Yes |
| CDL-33 | Second Skill, Skills in the agent, release notes | Yes |
| CDL-18 | Quotes, opening a source | Yes |
| CDL-19 | "Which emails are urgent?", uncertain and suspicious emails, examples | Yes |

## Risks

| Risk | Answer |
|---|---|
| The small agent model ranks badly | Measured with 10 made-up emails. Below 7 of 10, the two brief prompts get the routing model by one line of code, if the cost limit allows it |
| The model copies words inexactly | White space is ignored when code looks for them; one correction |
| A new choice of workflow changes other routes | Request analysis v4 differs from v3 only in the list of workflows; the labelled cases run once |
| Asking for a Skill makes each agent answer slower | One short call of about a second. The comparison of CDL-33 shows whether it is worth it |
