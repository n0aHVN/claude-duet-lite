# Contract: settings, trace and replies

## Settings (`application.properties`)

| Setting | Default | Meaning |
|---|---|---|
| `app.llm.call-retries` | `3` | Extra tries of one call |
| `app.llm.run-retries` | `4` | Extra tries of one run |
| `app.llm.retry-delay` | `1s` | First wait; doubles each time |
| `app.llm.run-limit` | `140s` | Time of one run; must be shorter than the 150 s of the page |
| `app.llm.pause-after` | `5` | Temporary failures in a row before a pause; `0` switches the pause off |
| `app.llm.pause` | `30s` | How long a model is left alone |

## Trace

One span of type `MODEL_CALL` for each try, also for one refused by the pause (`error_code` = `CIRCUIT_OPEN`, model named,
no tokens). `sanitized_args.try` holds its number.

## Reply of `POST /api/runs`

The form does not change. When the model fails: `status` = `FAILED`, `stopReason` = `MODEL_FAILED`, and `reply` names the
cause. When the time is over before a needed call: `status` = `LIMIT_REACHED`, `stopReason` = `OUT_OF_TIME`.
