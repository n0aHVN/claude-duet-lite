# Data model: Simple lookup

No database change. The new `stopReason` values are text in `run.stop_reason`.

## Search values (`Values`, answer of `lookup-arguments`)

| Field | Rule |
|---|---|
| `keywords` | words, or `none`; email only |
| `sender` | name or address, or `none`; email only |
| `from`, `to` | ISO 8601 with offset, or `none`; `from` before `to` |
| `unread_only` | true or false; email only |
| `max_results` | 1 to 20 |

The rules of the tool apply too (length, format). `none` is left out of the call. For the calendar only `from`, `to` and
`max_results` are used.

## Entry (`FoundEntries`, from the result of the tool)

| Field for the model | From |
|---|---|
| `id` | `source_id` |
| details | `metadata`, with times converted to the user's zone |
| `excerpt` | `excerpt` |
| `missing_fields` | `missing_fields` |

`provider_id` and `retrieved_at` are left out, because they help no answer.

## Lookup answer (`Answer`, answer of `lookup-answer`)

| Field | Rule |
|---|---|
| `status` | `answered` or `not_found` |
| `answer` | 1 to 2000 characters when answered, otherwise `none` |
| `source_ids` | when answered at least one, and only IDs of the entries; otherwise empty |

## Outcomes

| Case | `status` | `stopReason` |
|---|---|---|
| Answered | `COMPLETED` | `ANSWERED` |
| No entry, or none that answers | `COMPLETED` | `NOT_FOUND` |
| Tool failed, permission missing | `FAILED` | `RETRIEVAL_FAILED` |
| Answer without valid sources twice | `FAILED` | `INSUFFICIENT_EVIDENCE` |
| Search values wrong twice | `FAILED` | `INVALID_ARGUMENTS` |
| No time for the next step | `LIMIT_REACHED` | `OUT_OF_TIME` |
| Model failed | `FAILED` | `MODEL_FAILED` |
