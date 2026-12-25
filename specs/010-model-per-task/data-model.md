# Data model

No database change. `span` of type `MODEL_CALL` already records the model, also for failed calls.

## Settings

| Field | Rule | Starting value |
|---|---|---|
| `ModelSetup.default` | Required when a kind of work has no own model | `nvidia/nemotron-3.5-super-vl:free` |
| `ModelSetup.routing` | Optional; blank means default | `upstage/solar-mini-4-5` |
| `ModelSetup.email` | Optional; blank means default | blank |

## Kind of work

| Prompt | Kind |
|---|---|
| `request-analysis`, `skill-selection` | routing |
| `email-analysis` | email |
| any other, today `evidence-answer` | default |

## Evaluation run

| Field | Rule |
|---|---|
| `EvaluationRun.name` | Optional; `a-z`, `0-9` and `-`, at most 30 characters |
| `EvaluationRun.folder` | `baseline`, or `baseline-` and the name |

The files inside the folder keep the format of [spec 008](../008-evaluation/contracts/files.md).
