# Research: Prompts and Routing

**Date**: 2026-12-24. Items marked *(built)* already exist and pass their tests.

## R1. Structured answers *(built)*
- **Decision**: OpenRouter chat completions with a strict JSON schema, and only providers that support
  every parameter of the request (`require_parameters`).
- **Rationale**: without that flag a provider may ignore the schema silently.
- **Alternatives**: asking for JSON in the text only (weaker); a provider SDK (ties the app to one model).

## R2. Checking an answer *(built)*
- **Decision**: three steps in code: JSON, schema (`json-schema-validator` 3.0.9), business rules. Dates
  and times are checked in rules, not by schema patterns.
- **Rationale**: strict modes differ in the schema keywords they accept, and a valid form can still hold
  an impossible value.
- **Alternatives**: trusting strict mode alone.

## R3. Prompt files *(built)*
- **Decision**: `prompts/<name>/<version>/` with `system.md`, `user.md` and `schema.json`; `{{name}}`
  variables; SHA-256 over all three files after normalising line endings.
- **Rationale**: a version is a folder, so going back is one setting later (CDL-35). Git changes line
  endings on Windows, which would change the hash.
- **Alternatives**: prompts in Java strings (hard to review); a template engine (more than needed).

## R4. One checked call for both prompts
- **Decision**: move the loop "call, check, correct once" out of `EmailAnalyzer` into one class that takes
  a prompt, its values and a rule check. Both analyzers use it.
- **Rationale**: the correction limit must exist in one place.
- **Alternatives**: copying the loop.

## R5. Where a model call is recorded
- **Decision**: one `span` of type `MODEL_CALL` per call, with prompt name, version, hash, model, tokens and
  cost in `sanitized_args`. `run` keeps the totals. The unused `run.prompt_version` and `run.model_id` are
  removed in `V3`.
- **Rationale**: one run uses several prompts (router, then the brief), so one column cannot hold them.
  This replaces the earlier plan to add `prompt_hash` to `run`.
- **Alternatives**: a separate table (the span already has run, time, outcome and duration).

## R6. What the analyzer may say
- **Decision**: fixed lists for intent, capability, workflow and pattern in the schema, checked again
  against the registries. It also counts separate requests and may propose a question for the user.
- **Rationale**: an unregistered name can then never reach the policy engine.
- **Alternatives**: free text matched later.

## R7. Policy order
- **Decision**: refuse if the action is never allowed → ask if the description is invalid, unclear, holds
  more than one request or has confidence below 0.7 → registered workflow → multi-agent if eligible →
  direct tool for a single read → one agent.
- **Rationale**: refusing and asking come first, so low confidence can never start a pattern.
- **Alternatives**: letting the model choose (against ADR 0002).

## R8. Asking the user
- **Decision**: the run ends as `COMPLETED` with stop reason `CLARIFICATION_ASKED` and the question as its
  reply. The answer starts a run with `previous_run_id`; the analyzer gets both texts.
- **Rationale**: needs no new terminal state, so the constitution stays as it is.
- **Alternatives**: a waiting run (new state and expiry rules).

## R9. Patterns that are not built yet
- **Decision**: the route is recorded and the run ends as `FAILED` with stop reason
  `PATTERN_NOT_AVAILABLE`. Later tickets register their pattern and replace this.
- **Rationale**: routing can be finished and tested on 27/12 without pretending to do the work.
- **Alternatives**: waiting for CDL-15 and CDL-16.
