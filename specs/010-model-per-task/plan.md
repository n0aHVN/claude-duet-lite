# Implementation Plan: A model for each kind of work

**Branch**: `010-model-per-task` (spec name; work is on `main`) | **Date**: 2026-12-24 | **Spec**: [spec.md](./spec.md)

## Summary

The model client looks up the model by the name of the prompt it is asked to run. Three settings hold the names: default,
routing, email. The classes that call the model do not change. The evaluation program gets an optional run name, so a
second model setup is saved next to the baseline, and its report names the model per task.

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: existing only: the OpenRouter client and checked call of spec 002, the evaluation of spec 008

**Storage**: settings in `application.properties`; results as files under `evaluation/`. No database change: the call record
already has a field for the model

**Testing**: JUnit with a local stand-in for OpenRouter; no real model in tests

**Target Platform**: local Windows PC

**Project Type**: web application (backend only in this feature)

**Performance Goals**: no extra call and no extra waiting

**Constraints**: model names are public and in git; the key is not

**Scale/Scope**: three settings, four prompts today

## Constitution Check

Checked before research and again after design: **pass, no exceptions**.

| Principle | How the design meets it |
|---|---|
| I. Simplest pattern | A lookup by prompt name; no router model and no fallback chain |
| II. Backend decides | Only settings choose the model; no request, email or answer reaches the lookup |
| III. Determinism | Same prompt, same model; still at most one correction and no automatic repeat |
| IV. Evidence | Not affected |
| V. Defence in depth | Checks and policy engine stay the same for every model |
| VI. Evaluation | The paid model is measured on the fixed set before it is trusted |
| Non-negotiables | No key in settings files, reports or messages; made-up data only |

## Project Structure

### Documentation (this feature)

```text
specs/010-model-per-task/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── checklists/requirements.md
├── contracts/settings-and-command.md
└── tasks.md            # created by /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/main/java/com/claudeduet/llm/          # OpenRouterClient, ModelClient, CheckedCall
backend/src/main/java/com/claudeduet/evaluation/   # Evaluation, EvaluationReport
backend/src/main/resources/application.properties
backend/src/test/java/com/claudeduet/llm/, evaluation/
evaluation/baseline-solar/                         # answers.json and report.md of the second setup
```

**Structure Decision**: the lookup stays inside `OpenRouterClient`, because it is the only class that sends a model name.

## Risks

- A setting of the owner's PC can still replace the starting values. The report and the call record show the model really used.
- 31 cases and one run per model give rough numbers: one case is about 3 percentage points.
- Skill choice moves to Solar too, but the trigger cases of CDL-13 were measured with the free model. They have to be run again.

## Complexity Tracking

None.
