# Contract: daily brief and urgent emails

| Workflow | Reads | Shows |
|---|---|---|
| `daily-brief` | email and calendar | the whole brief |
| `urgent-emails` | email | emails that need the user, number of low ones, suspicious ones |

The prompt `request-analysis` v4 lists both names in `known_workflow`; nothing else differs from v3.

Both take received emails, read or unread, from 12:00 of the day before until now, and at most 20. `daily-brief` takes all events of
today, at most 20. Times are in the user's time zone.

## Stages and exits

```text
read ──► facts ──► rank ──► write ──► check ──► COMPLETED, or PARTIAL if one source is missing
 │         │         │         │         │
 │         └─────────┴─────────┴─────────┴────► FAILED, STAGE_FAILED: only the name of the step is shown
 └─ no source could be read ──────────────────► FAILED, RETRIEVAL_FAILED
any stage: a limit of the run is reached ─────► LIMIT_REACHED
```

A model stage gets one correction. No stage runs after a failed one.

| End | Status | Stop reason |
|---|---|---|
| Brief from all its sources | `COMPLETED` | `ANSWERED` |
| Brief without one source | `PARTIAL` | `SOURCE_MISSING` |
| Neither source read | `FAILED` | `RETRIEVAL_FAILED` |
| A stage failed | `FAILED` | `STAGE_FAILED` |
| Time, tokens, cost or steps used up | `LIMIT_REACHED` | the limit |

## Prompt `email-ranking` v1

Gets the rubric of the Skill, now, today's meetings (`not read` for `urgent-emails`) and the unranked emails. Returns `emails`, one entry for each label:

| Field | Rule |
|---|---|
| `label` | each given label exactly once |
| `quote` | words copied from the email that support the priority; `none` only for low |
| `reason` | one sentence, at most 200 characters, in the language of the request |
| `uncertain` | true when the text does not support a clear choice; then the lower priority |
| `suspicious` | true when it asks for a password, a payment or changed account data; then the priority is low |
| `priority` | `high`, `normal`, `low` |

## Prompt `brief-writing` v1

Gets the procedure and output format of the Skill, the request, now, the meetings, and the high and normal emails with their ranking.
Returns:

| Field | Rule |
|---|---|
| `language` | `en` or `vi`, the language of the request; `en` for any other |
| `today` | one sentence, at most 200 characters; `none` for `urgent-emails` |
| `emails` | one entry for each given email: `label`, `line` (reason and next step, at most 200 characters) |
| `meeting_notes` | `meeting`, `email`, `note`: an email that is about this meeting, with both values if they differ; may be empty. A note without a known label is left out |
| `next_actions` | at most five: `action`, `labels` (at least one, no meeting that is over); empty for `urgent-emails` |

Code writes everything else and numbers the sources `[1]`, `[2]` in the order of their first use.
