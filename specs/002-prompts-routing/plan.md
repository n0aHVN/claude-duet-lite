# Implementation Plan: Prompts and Routing

**Branch**: `002-prompts-routing` (spec name; work is on `main`) | **Date**: 2026-12-24 | **Spec**: [spec.md](./spec.md)

## Summary

Versioned prompt files are filled by code, sent to OpenRouter with a strict schema and checked by code
before use. The same checked call serves two prompts: one analyses an email, one describes a request.
A policy engine without any model then selects the pattern and records why.

The email part was coded before this plan existed. It is kept where it fits; what is missing is
generated as tasks, and `/speckit-converge` checks the result.

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot 4.2.1 with Jackson 3 (existing); `com.networknt:json-schema-validator`
3.0.9 (added with the email part)

**Storage**: PostgreSQL 16, Flyway `V3`; prompt files on the classpath

**Testing**: JUnit, Testcontainers, a fake model server; no test calls a real model

**Target Platform**: local Windows PC, loopback only

**Project Type**: web application (backend only in this feature)

**Performance Goals**: a route decision within one model call, or two after a correction

**Constraints**: 5 s to connect and 60 s per model call; at most 4000 output tokens; no key, prompt or
email text in logs; public repository

**Scale/Scope**: one user, two prompts, one registered workflow at first

## Constitution Check

Checked before research and again after design: **pass, no exceptions**.

| Principle | How the design meets it |
|---|---|
| I. Simplest pattern | One model call per prompt; the simplest suitable path is selected |
| II. Backend decides | The analyzer only describes; the policy engine selects; names must be registered |
| III. Determinism | Schema and rules in code; one correction; failed calls are not repeated |
| IV. Evidence | An email quote must occur in the email; missing values are `unknown` |
| V. Defence in depth | Marked parts, escaping, schema, rules and policy are separate controls |
| VI. Evaluation | Success and failure tests; five samples now, labelled routes for CDL-14, full set in CDL-20 |
| Non-negotiables | Existing terminal states only; nothing is written to Gmail or Calendar |

## Project Structure

### Documentation (this feature)

```text
specs/002-prompts-routing/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── checklists/requirements.md
├── contracts/email-analysis.md, contracts/request-analysis.md, contracts/rest-api.md
└── tasks.md            # created by /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/main/java/com/claudeduet/
├── llm/           # prompt files, OpenRouter client, checked call with one correction, email analysis
├── routing/       # request analysis, registries, policy engine, run service
├── persistence/   # run (changed), route_decision (new)
├── api/           # POST /api/runs
└── evaluation/    # sample runner
backend/src/main/resources/
├── prompts/email-analysis/v1/, prompts/request-analysis/v1/
└── db/migration/V3__routing.sql
backend/src/test/java/com/claudeduet/   # same packages
evaluation/prompt-v1/                      # made-up emails, outputs, log
```

**Structure Decision**: the existing backend packages; `routing` may read `llm` but not run tools.

## Delivery order

| Ticket | Delivers | Dates |
|---|---|---|
| CDL-12 | Email analysis and samples first (due 26/12, 22:00), then request analysis and call records | 25/12–26/12 |
| CDL-14 | `V3`, registries, policy engine, `POST /api/runs`, ADR 0003 | 27/12 |

## Risks

- OpenRouter may not be accepted by the mentor. Only `OpenRouterClient` and three settings depend on it.
- The chosen model may not support strict schemas; the call then fails with a clear 404 message.
- The model's confidence is not calibrated. 0.7 is a starting value, measured in CDL-20.

## Complexity Tracking

None.
