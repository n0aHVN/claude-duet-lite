# Contract: Agent loop

## One step
1. Check the budget and shorten the history if needed.
2. Ask the model with the tool list, `tool_choice` `auto`, `parallel_tool_calls` true.
3. For each asked read: known label, repetition, permission, values, budget. Then run it, at most 2 at once.
4. Return all results together, in the order asked, each with its `tool_call_id`.

A step starts only if there is room for it and for the final answer after it. The final answer uses the same history; its
own rules replace the first message.

A result is `{"is_error": false, "items": […], "more_available": false}` or
`{"is_error": true, "code": "…", "message": "…"}`. Only code sets `is_error`. An opened email also says `truncated`. Every date
has its weekday, because models often get it wrong.

The agent must give `from` for the calendar. A Gmail search without it gets one year back from code: the tool alone would cover
7 days, and an older email would look as if it did not exist. Every refused read is recorded with the decision `DENY`.

| Refused read | `code` |
|---|---|
| Not on the list | `INVALID_TOOL` |
| Needs approval | `APPROVAL_REQUIRED`; the run ends as waiting |
| Wrong values, unknown label | `INVALID_ARGUMENTS` |
| More than 5 in one step | `TOO_MANY_READS` |
| No time left for it | `OUT_OF_TIME` |
| Result does not fit into the history | `NO_SPACE` |

## Why the model stopped

| Reason from the provider | Handling |
|---|---|
| `tool_calls` | run the reads; a text next to them is not an answer |
| `stop` with text | final answer turn; the text itself is not used |
| `stop` with text before any read | one correction, because an earlier reply is no evidence |
| `stop` without text | one correction, then `NO_DECISION` |
| `length` | never used, not even its reads; the run ends `MODEL_FAILED` |
| `content_filter`, refusal | the run ends `MODEL_FAILED` |
| `error` | temporary failure of spec 012: tried again within the budget |
| anything else | the run ends `MODEL_FAILED` |

## Final answer
`tool_choice` `none`, JSON schema, one correction.

| Field | Rule |
|---|---|
| `status` | `answered`, `partial`, `not_found`, `ask_user` |
| `answer` | up to 2000 characters for `answered` and `partial`, otherwise `none` |
| `source_labels` | at least one for `answered` and `partial`, only labels read in this run or known details |
| `question` | for `ask_user` one question, otherwise `none` |

## Exits

| Exit | `status`, `stopReason` |
|---|---|
| Finished | set by the completion check below |
| Step limit | `LIMIT_REACHED`, `STEP_LIMIT` |
| Token or cost limit | `LIMIT_REACHED`, `TOKEN_LIMIT` or `COST_LIMIT` |
| Time limit | `LIMIT_REACHED`, `OUT_OF_TIME` |
| No progress | `LIMIT_REACHED`, `NO_PROGRESS` |
| Hand-over | `COMPLETED`, `HANDED_OVER` |

At a limit the model writes what it found, if that still fits. Otherwise code names up to 10 items that were read.

## Completion check
Code, in this order. The model's own status can only lower the result.

| Found | Result |
|---|---|
| Every read failed | `FAILED`, `RETRIEVAL_FAILED` |
| Not found, but nothing was read | `FAILED`, `NO_DECISION` |
| No valid sources after one correction | `FAILED`, `INSUFFICIENT_EVIDENCE` |
| Answered, but one source type could not be read, or `partial` | `PARTIAL`, `SOURCE_MISSING` |
| Not found, and an opened email was cut | `PARTIAL`, `SOURCE_CUT` |
| Not found, and a source type could not be read | `PARTIAL`, `SOURCE_MISSING` |
| Not found | `COMPLETED`, `NOT_FOUND`, with where the app looked and whether an email was deleted meanwhile |
| Answered | `COMPLETED`, `ANSWERED` |

## Permissions

| Tool | Permission | Reason | Risk |
|---|---|---|---|
| `gmail_search_messages` | `ALLOW` | find the email that a question is about | medium: private previews, text of strangers |
| `gmail_get_message` | `ALLOW` | read the text that a preview cuts off | high: the most text written by strangers |
| `calendar_list_events` | `ALLOW` | find a meeting and its times | medium: private details, text of strangers |
| `gmail_create_draft`, `calendar_create_event` | `ASK` | listed when CDL-24 and CDL-29 build them; until then a stand-in in the tests | high |
| anything else | `DENY` | | |

## Trace

| Span type | Name | Kept |
|---|---|---|
| `MODEL_CALL` | prompt | as today, plus step number and stop reason |
| `TOOL` | tool | as today, plus step number |
| `AGENT` | `exit`, `plan`, `compaction` | exit reason; plan step states; tokens before and after |
