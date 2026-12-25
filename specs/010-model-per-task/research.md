# Research

## R1. How the model is chosen
- **Decision**: `OpenRouterClient` looks up the model by prompt name. `request-analysis` and `skill-selection` are routing,
  `email-analysis` is email, every other prompt uses the default.
- **Rationale**: the prompt name already reaches the client with every call, so no caller changes and none can forget it.
- **Alternatives**: a client per kind of work (more objects to wire); a model parameter in each call (spreads the choice);
  automatic fallback (the owner decided against it; waits over 60 s before the second try and hides which model is weak).

## R2. Where the names are kept
- **Decision**: starting values in `application.properties`, replaceable by `OPENROUTER_MODEL`, `OPENROUTER_MODEL_ROUTING` and
  `OPENROUTER_MODEL_EMAIL`. An empty own model means the default model.
- **Rationale**: names are not secret. In git, everyone runs the same pinned models, and a change is visible in history.
- **Alternatives**: only in the private settings file (each PC differs, as happened on 24/12 with a random free model).

## R3. The models (public list of OpenRouter, read on 24/12/2026)
| Model | Input / output, USD per 1M tokens | Structured output |
|---|---|---|
| `nvidia/nemotron-3.5-super-vl:free` | 0 / 0, limited calls per day | yes |
| `upstage/solar-mini-4-5` | 0.03 / 0.12 | yes |

Structured output is needed, because the client only accepts providers that support the agreed form.

## R4. Results next to each other
- **Decision**: an optional run name. Without it the folder is `evaluation/baseline/`, with the name `solar` it is
  `evaluation/baseline-solar/`. Names hold only small letters, digits and hyphens.
- **Rationale**: the free baseline stays untouched, and a name cannot point outside the folder.
- **Alternatives**: several models in one answers file (changes the saved format and mixes runs).

## R5. The warning about several models
- **Decision**: the report lists the model per task and warns only when one task has answers of more than one model.
- **Rationale**: different models for different tasks are now normal; the old warning would always show.
