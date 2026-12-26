# Data model: Reliable model calls

No database change.

## Run budget (`RunBudget`, in memory, one for each run)

| Field | Meaning | Default |
|---|---|---|
| extra tries left | shared by all model calls of the run | 4 |
| extra tries for each call | tries after the first one | 3 |
| deadline | start of the run plus the time limit | 140 s |
| waits | see [research.md](./research.md), R4 | from 1 s |

Rules: an extra try needs one extra try left in the call, one left in the run, and time for the wait and one full attempt.
A correction needs only time. Programs without a run use one budget with the defaults for each checked call.

## Model state (`CircuitBreaker`, in memory, one for each model)

| State | Calls | Next |
|---|---|---|
| Normal (closed) | allowed | 5 temporary failures in a row: paused |
| Paused (open) | refused with `CIRCUIT_OPEN` | after 30 s: trial |
| Trial (half-open) | exactly one allowed, others refused | works: normal; fails: paused |

## Failure reasons (`ModelException.Reason`)

| Reason | Tried again | New |
|---|---|---|
| `RATE_LIMITED`, `UNAVAILABLE` | yes | |
| `NOT_CONFIGURED`, `REJECTED`, `REFUSED`, `CUT_OFF` | no | |
| `CIRCUIT_OPEN`: the model is paused | no | yes |
| `OUT_OF_TIME`: too little time is left to start | no | yes |

A failure also carries the wait that the provider asked for, if it sent one.

## Span, type `MODEL_CALL`

`sanitized_args` gets `try`: 1 for the first try of a checked call, then counting on, also for the correction.
