# Implementation Plan: Simple lookup

**Branch**: `013-simple-lookup` (spec name; work is on `main`) | **Date**: 2026-12-25 | **Spec**: [spec.md](./spec.md)

## Summary

`DirectLookup` runs five fixed steps for a request with the route `DIRECT_TOOL`: code picks the tool, the model proposes
search values, `ToolExecutor` makes the one call, the model answers from the entries, code checks the source IDs and
writes the source lines. There is no loop. `RunService` calls it and ends the run with its outcome.

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot 4, existing only

**Storage**: no database change; the reply is saved in `run.reply` like every reply

**Testing**: JUnit; whole runs over HTTP with a stand-in for Google and for the model, Testcontainers for the database;
an opt-in test of both prompts with the real model and made-up entries

**Target Platform**: local Windows PC

**Project Type**: web application (backend only in this feature)

**Performance Goals**: at most three model calls without retries and corrections; a target for P95 comes with CDL-46

**Constraints**: the run budget of spec 012 (140 s, 4 extra tries); one tool call takes at most 35 s; email and calendar
text only goes to providers that keep nothing

**Scale/Scope**: one user, at most 20 entries of 500 characters each

## Constitution Check

Checked before research and again after design: **pass, no exceptions**.

| Principle | How the design meets it |
|---|---|
| I. Simplest pattern | Fixed steps and one tool call. The agent loop stays for questions that need more (CDL-15) |
| II. Backend decides | Code picks the tool and the source; the model only fills in values, which `ToolExecutor` authorizes and validates |
| III. Determinism | Both answers of the model follow a schema and rules, with one correction; the run budget applies |
| IV. Evidence | An answer needs IDs of entries that were read. Code writes the source lines. Empty, unreadable and unreliable are different outcomes |
| V. Defence in depth | Entries are escaped data in the prompt; no tool call is possible after reading; zero data retention is required for each call with private text |
| VI. Evaluation | Tests for each outcome; prompts checked with the real model on made-up entries; more cases in CDL-34 |
| Non-negotiable controls | Read-only tools, no private text in log or trace, every run ends with a status |

## Project Structure

### Documentation (this feature)

```text
specs/013-simple-lookup/
├── plan.md, research.md, data-model.md, quickstart.md, tasks.md
├── checklists/requirements.md
└── contracts/lookup.md
```

### Source Code (repository root)

```text
backend/src/main/java/com/claudeduet/
├── harness/DirectLookup.java        new: the five steps and the outcomes
├── grounding/FoundEntries.java      new: entries for the prompt, their IDs and source lines, times in the user's zone
├── routing/RunService.java          runs DIRECT_TOOL
├── routing/RequestAnalyzer.java     shares the text of the earlier messages
└── llm/OpenRouterClient.java        model for both prompts; zero data retention for lookup-answer
backend/src/main/resources/
├── prompts/lookup-arguments/v1/     system.md, user.md, schema.json
├── prompts/lookup-answer/v1/        system.md, user.md, schema.json
└── application.properties           app.time-zone
backend/src/test/java/com/claudeduet/
├── grounding/FoundEntriesTests.java
├── harness/DirectLookupTests.java   rules for values, sources, outcomes, limits; no database
├── api/LookupTests.java             whole runs over HTTP
└── live/LiveLookupTests.java        opt-in: real model, made-up entries
```

**Structure Decision**: the steps belong to `harness`, which owns execution. `grounding` owns citations, and the agent of
CDL-15 will need the same entries and source lines.

## Complexity Tracking

No violations.
