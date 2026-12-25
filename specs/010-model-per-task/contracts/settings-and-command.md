# Contract: settings and evaluation command

## Settings
| Environment variable | Property | Used for |
|---|---|---|
| `OPENROUTER_API_KEY` | `app.llm.api-key` | all models; secret, never in git |
| `OPENROUTER_MODEL` | `app.llm.model` | everything without an own model |
| `OPENROUTER_MODEL_ROUTING` | `app.llm.routing-model` | choosing the route and the Skill |
| `OPENROUTER_MODEL_EMAIL` | `app.llm.email-model` | reading an email |

A variable that is missing keeps the starting value of `application.properties`. One that is set but empty means: use the
default model; an empty `OPENROUTER_MODEL` means there is no default.

| Case | Result |
|---|---|
| No key, or no model for this call | `NOT_CONFIGURED`, names the settings, nothing is sent |
| Unknown model, no credit, limit reached | The causes of spec 002; one request, no other model |

## Evaluation command
Arguments: `[continue | grade] [run name]`, in any order.

| Arguments | Effect |
|---|---|
| none | All cases, saved in `evaluation/baseline/` |
| `solar` | All cases, saved in `evaluation/baseline-solar/` |
| `continue solar` | Only the cases of that run that are not measured |
| `grade solar` | Report of that run again, without a model |
| more than one name, or a name with other characters | Refused before the first call |

In the report, the line `Model` is replaced by one line per task: `- Model for route: upstage/solar-mini-4-5`.
