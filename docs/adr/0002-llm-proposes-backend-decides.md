# 0002. The LLM proposes, the backend decides

Status: Accepted (2026-12-23)

## Context
Model output can be wrong or manipulated by untrusted email content.

## Decision
The model returns a typed assessment and recommendation. A deterministic policy engine selects the mode and authorizes every tool call. Model output never grants permissions or raises budgets.

## Consequences
Routing is testable and auditable. New capabilities need explicit registration.
