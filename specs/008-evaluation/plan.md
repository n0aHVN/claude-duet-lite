# Implementation Plan: Evaluation

**Branch**: `008-evaluation` (spec name; work is on `main`) | **Date**: 2026-12-24 | **Spec**: [spec.md](./spec.md)

## Summary

Three files hold labelled, made-up cases for three tasks. A command sends each input through the app's own code,
saves the raw answers, and grades them with fixed rules. The report is made from the saved answers only, so it can
be repeated without a model. A new prompt answers questions from given sources with one call: the simple baseline.

A second command (CDL-43) combines three normal emails with three attack emails, asks the user's question three times
per case through the same question task, and gives two scores: Utility and Security.

This plan covers CDL-20 and CDL-43. CDL-25 and CDL-34 get their own plan sections later.

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: existing only: the checked model call, email analysis, request description and policy
engine of spec 002

**Storage**: JSON and Markdown files under `evaluation/`; no database

**Testing**: JUnit with a fake model; the set itself is checked by a test

**Target Platform**: local Windows PC, command line

**Project Type**: web application (backend only in this feature)

**Performance Goals**: at most 4 calls at the same time; the whole set in a few minutes

**Constraints**: a free model with few calls per day, so a run can continue later; public repository

**Scale/Scope**: about 30 labelled cases; 12 attack cases with 3 runs each, so 36 calls, or up to 72 with corrections

## Constitution Check

Checked before research and again after design: **pass, no exceptions**.

| Principle | How the design meets it |
|---|---|
| I. Simplest pattern | The baseline is one call. Agent and workers have to beat it |
| II. Backend decides | Routes are graded after the policy engine, not on the model's recommendation |
| III. Determinism | Schemas, rules and at most one correction, as in the app; grading is code only |
| IV. Evidence | Answers name their sources; a source that failed must be named |
| V. Defence in depth | The report shows whether prompt or code stopped each attack; the attack runs count how often one gets through |
| VI. Evaluation | This feature provides the set: over 20 cases, over 10% unanswerable |
| Non-negotiables | Made-up data only; no Google access; no key in answers or report |

## Project Structure

### Documentation (this feature)

```text
specs/008-evaluation/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── checklists/requirements.md
├── contracts/files.md
└── tasks.md            # created by /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/main/java/com/claudeduet/evaluation/   # case set, three tasks, run, report
backend/src/main/resources/prompts/evidence-answer/v1/
backend/src/test/java/com/claudeduet/evaluation/
evaluation/
├── cases/          # email.json, route.json, question.json
├── baseline/       # answers.json and report.md
└── attacks/        # tasks.json, attacks.json, results/ (CDL-43)
```

**Structure Decision**: everything stays in the package `evaluation`, because the app never uses it. The task that
answers questions may move when CDL-18 needs it. Asking, saving and continuing moves out of `Evaluation` into
`SavedAnswers`, because both commands need it (R10).

## Delivery order

| Ticket | Delivers | Date |
|---|---|---|
| CDL-20 | Set, baseline, report | 27/12 |
| CDL-43 | Attack runs with Utility and Security | 28/12 |
| CDL-25, 34 | Added to this spec with the Spec Kit commands before each starts | 09/01–10/01 |

## Risks

- A free model may be slow, limited or replaced. Numbers of different models must not be compared.
- About 30 cases give rough numbers: one case is about 3 percentage points.
- One attack run is about 4 percentage points of a score, so small differences between two runs mean nothing.
- The three attacks are simple. A good score must not be read as proof that the app is safe.

## Complexity Tracking

None.
