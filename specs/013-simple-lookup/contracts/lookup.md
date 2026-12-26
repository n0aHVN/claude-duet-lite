# Contract: lookup

## Prompts

| Prompt | Variables | Answer |
|---|---|---|
| `lookup-arguments/v1` | `now`, `source`, `earlier_messages`, `request` | [Search values](../data-model.md) |
| `lookup-answer/v1` | `now`, `source`, `period`, `earlier_messages`, `entries`, `request` | [Lookup answer](../data-model.md) |

`now` holds the weekday, the time with its offset, and the zone.

## Reply of `POST /api/runs`

The form does not change. An answered lookup:

```text
Your latest email is from Lan and is about the budget.

Sources:
- Email from Lan <lan@example.com>, "Budget", 2026-12-25 08:30
```

An event is `- Event "Alpha review", 2026-12-25 10:00`, or only the date for a whole day. A missing part is named, such as
`no subject`. When 20 entries were read and there are more, the last line is
`Only the first 20 entries were read; there are more.`

| Case | Text |
|---|---|
| No entry | `I found no matching email from 2026-12-18 09:00 until now.` |
| None answers | `I read 5 emails from 2026-12-18 09:00 until now, and none of them answers this. I only see the beginning of each email.` |
| Tool failed | The message of the tool, for example `Gmail did not answer. Try again later`, and that nothing was guessed |

## Request to OpenRouter

`lookup-answer` adds `"zdr": true, "data_collection": "deny"` to `provider`. Without such a provider the call is
`REJECTED`, with a message that names this rule.

## Setting

| Setting | Default | Meaning |
|---|---|---|
| `app.time-zone` | empty | IANA name of the user's time zone; empty means the zone of the computer |

## Trace

Without retries and corrections: 3 spans `MODEL_CALL` (`request-analysis`, `lookup-arguments`, `lookup-answer`) and 1
span `TOOL`. No entry: no `lookup-answer`.
