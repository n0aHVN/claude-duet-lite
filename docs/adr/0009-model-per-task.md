# 0009. A model for each kind of work

Status: Accepted (2026-12-24)

## Context
One free model did everything. It is limited per day, was unavailable several times, and never answered a message with two requests in one. A paid model is not needed for every call.

## Decision
- Settings give routing (choosing the route and the Skill) its own model, and reading an email an optional one. Everything else uses the default model.
- Starting values: `anthropic/claude-haiku-5.5` for routing, `upstage/solar-mini-4-5` for the agent, `nvidia/nemotron-3.5-super-vl:free` as default, none for email.
- Changed on 2026-12-27: routing started with `upstage/solar-mini-4-5`. That model asked where to look although the request named the email, and Haiku does not. One simple lookup now costs about 0.001 USD instead of 0.00013.
- Only settings choose a model. A failed call is reported and never moves to another model.

## Consequences
- The names are pinned in git; environment variables can replace them. The call record shows the model really used.
- Routing needs credit on the OpenRouter account. Without it, routing fails with that cause while other calls go on working.
- A new model is measured on the [evaluation set](../../evaluation/README.md) before it is used. Results: [test plan](../08-test-and-evaluation-plan.md).
- Automatic fallback was not chosen: it can wait a minute before the second try and hides which model is weak.
