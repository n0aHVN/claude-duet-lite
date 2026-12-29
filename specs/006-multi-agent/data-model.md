# Data Model: Multi-agent Review

No migration. The types below are Java records; saved are only rows in tables that exist.

## WorkerBrief
| Field | Rule |
|---|---|
| `worker` | `EMAIL_WORKER` or `CALENDAR_WORKER`, a `Caller` of the tool policy |
| `goal` | Fixed text of code, with the topic marked as data |
| `scope` | Topic (1 to 60 characters, or none), period `from`–`to`, language; what is out of scope |
| `input` | The first reads: tool and arguments |
| `tools` | Names, from the tool policy |
| `output` | Name of the prompt with the schema, at most 10 findings, 30 for events |
| `budget` | Steps, tokens, cost, seconds |
| `stopRule` | Done when the findings are written, or when the first limit is reached |

## ReviewScope
| Field | Rule |
|---|---|
| `topic` | One to three words that occur in emails and events, or none |
| `emails`, `events` | Periods. Default: the last 7 days until now; now until 7 days ahead. `from` before `to`, at most 366 days |
| `periodNamed` | Whether the user named one; the report shows the days in both cases |
| `language` | `vi` or `en`; another language counts as `en` |

## Finding
| Field | Rule |
|---|---|
| `statement` | 1 to 300 characters, one line |
| `sources` | Labels of items that this worker read. Email: 1 to 3; calendar: exactly 1 |
| `quotes` | Label and copied words. At least one that is found for each opened email among the sources |
| `uncertain` | Shown as a mark in the report |

A checked finding gets the label `E1`, `E2` … or `C1`, `C2` … and keeps the places of its quotes.

## WorkerResult
| Field | Rule |
|---|---|
| `status` | `COMPLETED`, `LIMIT_REACHED` (with findings), `FAILED` |
| `reason` | Null when completed. `OUT_OF_TIME`, `STEP_LIMIT`, `TOKEN_LIMIT`, `COST_LIMIT`, `RETRIEVAL_FAILED`, `MODEL_FAILED`, `INVALID_OUTPUT`, `NO_EVIDENCE` |
| `findings` | Checked ones only, at most 10, 30 for events |
| `gaps` | Written by code: days with more items, days not read, limit of opened emails, more findings than allowed, events left out |
| `counts` | Read, opened, accepted, refused by reason, steps, tokens, cost |
| `items` | What the worker read, so that code can write the sources |

A worker without findings that read something is `COMPLETED`: nothing was found.

## Pair
`email` (label E), `event` (label C), `relation` (`AGREE`, `DISAGREE`), `about` (`TIME`, `PLACE`, `STATE`). Unique for each email, event and thing (`about`), at most 10. Code drops a pair whose email names neither the event nor its day.

## Rows in `span`
| `type` | `name` | `outcome` | Numbers and fixed words in `sanitized_args` |
|---|---|---|---|
| `WORKER` | `email`, `calendar` | `COMPLETED`, `LIMIT_REACHED`, `FAILED`; the reason in `error_code` | `from`, `to`, `has_topic`, `tools`, the four limits, `started_ms` after the start of the run, `read`, `opened`, `findings`, `refused`, `steps`, `tokens`, `cost_usd` |
| `REVIEW` | `disagreement` | `LEFT_TO_USER` | `about`, `email_source`, `event_source` (positions in `evidence`) |

The topic is a word of the user and is not recorded, as search words today. When a review was continued, the newest row of a worker counts.

## `run_step`
Keys of a worker begin with its scope: `email:worker-step-1`, `calendar:read-…-1`. Other keys stay as they are.

## End of a review
| Workers | Pairs | Status | Reason |
|---|---|---|---|
| Both completed, findings exist | done, or not needed | `COMPLETED` | `ANSWERED` |
| Both completed, no findings | – | `COMPLETED` | `NOT_FOUND` |
| Both completed | failed or no budget | `PARTIAL` | `NOT_COMPARED` |
| At least one reached a limit, none failed | done when both have findings | `PARTIAL` | `WORKER_LIMIT` |
| One failed | – | `PARTIAL` | `WORKER_FAILED` |
| Both failed | – | `FAILED` | `WORKER_FAILED` |

The first row that fits from below counts: a failure before a limit, a limit before `NOT_COMPARED`. A worker that reached a limit without
any finding counts as failed.
