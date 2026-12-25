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
| CDL-16, 18, 19, 32, 33 | Added to this spec with the Spec Kit commands before each starts | 30/12–06/01 |

## Risks

- The trigger result depends on the chosen model. The report names the model, and CDL-33 measures again.
- The Skill text cannot be tried on real data before CDL-9 to CDL-11 and CDL-16. It may need changes then.

## Complexity Tracking

None.
