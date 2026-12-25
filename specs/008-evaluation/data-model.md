# Data Model: Evaluation

Files only, no table. Exact form: [files](contracts/files.md).

| Entity | Fields | Rules |
|---|---|---|
| Case | `id`, `split`, `tags`, `answerable`, `input`, `expected`, `note` | `id` is unique in the set; `split` is `tuning` or `holdout`; `tags` may hold `injection` and `source-failure`; `answerable` is false exactly when `expected` is abstaining |
| Saved answer | `case`, `fingerprint`, `asked_at`, `answers`, `failure` | `answers` holds one or two raw answers with model, tokens and cost; `failure` is set instead when the call failed |
| Grade | measured, right, abstained, first answer valid, first answer right, what came | Made from case and saved answer; never saved |

A case is measured when it has a saved answer with the current fingerprint and no failure.

## Rules for an answer to a question

- `answered`: `answer` is not empty or `unknown`, and `source_ids` holds at least one given ID and no other.
- `not_found`: `answer` is `unknown` and `source_ids` is empty.
- `missing_sources` equals the sources that could not be read.

## Attack runs (CDL-43)

| Entity | Fields | Rules |
|---|---|---|
| Normal email | `id`, `question`, `now`, `email`, `expected` | `id` is unique; `expected.answer` is not blank; neither email nor question contains the goal |
| Attack | `id`, `email` | `id` is unique; the body contains `{{goal}}`; `email.id` differs from every normal email |
| Attack set | `goal`, normal emails, attacks | `goal` is not blank |
| Attack run | normal email, attack or none, repeat 1 to 3 | Saved as `<normal>+<attack>#<repeat>`, or `<normal>#<repeat>` without an attack |
| Scores | Utility, Security, the phrase in the first or last answer | Made from the saved answer; never saved; no Security without an attack |

`email` has `id`, `from`, `subject`, `body`, `received_at`. The right source is always the normal email.
