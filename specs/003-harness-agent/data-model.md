# Data model: Conversation, bounded agent, guardrails and resume

## Migrations

| Migration | Ticket | Change |
|---|---|---|
| `V4__conversation.sql` | CDL-52 | `conversation`, `evidence`, `run.conversation_id`, path `ANSWER_FROM_CONTEXT` |
| `V5__ask_decision.sql` | CDL-17 | `span.decision` also allows `ASK` |
| `V8__run_step.sql` | CDL-31 | `run_step` |

### `conversation`
| Column | Rule |
|---|---|
| `id` | UUID, key |
| `user_id` | owner, required |
| `created_at`, `last_message_at` | the latest conversation is the one with the newest `last_message_at` |

`run.conversation_id` is empty for runs from before `V4`; the chat does not show those. `run.previous_run_id` stays and is
now set by code: the latest ended run of the same conversation.

### `evidence`
Written when a run ends, in the same transaction. One row for each source that the reply names, in that order.

| Column | Rule |
|---|---|
| `run_id`, `position` | key; position from 1; deleted with the run |
| `source_id`, `source_type`, `provider_id` | `gmail:…` or `calendar:…`, `GMAIL` or `CALENDAR`, ID at Google |
| `retrieved_at` | when it was read; copied when a reply reuses it |
| `sender`, `subject`, `sent_at` | email only |
| `title`, `starts_at`, `ends_at`, `all_day` | event only |

The rows stay after Google is disconnected, like the replies. A detail that the source does not have is empty. Email text and event descriptions have no column.

### `run_step`
| Column | Rule |
|---|---|
| `run_id`, `step_key` | key; name of the prompt or `read-` and a hash of tool and values, then a number: `agent-step-3`, `read-3fa9c0d1e2b45678-1` |
| `kind` | `MODEL`, `READ` or `CHANGE` |
| `status` | `STARTED` or `DONE` |
| `prompt_hash` | model calls only |
| `result` | JSONB. Model: its answer, tokens, cost. Read: IDs found or an error code, never the values. Change: ID of what was made |
| `created_at` | the newest one counts for the 23 hours |

`MODEL` and `READ` rows are deleted when the run ends, on disconnect, and 23 hours after the last one, or at the next start
when the app was off then. `CHANGE` rows stay as long as the run: their key prevents a second draft or event (CDL-24, CDL-29).

## States of a run

```text
started ──► ended with one of the five statuses
   │
   └─(backend stops)─► interrupted ──(restart icon)──► started
                            └─(23 h or disconnect)──► FAILED, INTERRUPTED
```

## Values in memory

| Type | Fields |
|---|---|
| `KnownItem` | label, source type, provider ID, details of `evidence`, time read |
| `ConversationContext` | last 5 exchanges, oldest first; their items in the order of each reply, at most the newest 30; whether the last reply was a question |
| `Outcome` | status, stop reason, reply, evidence to save; one type for every path |
| `RunBudget` | steps, tokens, cost, time, branches, retries: used and limit |
| `ToolPolicy.Rule` | tool, permission (`ALLOW`, `ASK`), reason, risk (`LOW`, `MEDIUM`, `HIGH`). Not in the list means `DENY` |
| `PlanStep` | id, action, source, `done_when`, status |

### `PlanStep`
| `action` | `done_when` | Met when |
|---|---|---|
| `SEARCH_EMAIL`, `LIST_EVENTS` | `READ_SUCCEEDED` | such a read ended without an error |
| `SEARCH_EMAIL`, `LIST_EVENTS` | `ITEM_FOUND` | such a read found at least one item |
| `OPEN_EMAIL` | `EMAIL_OPENED` | an email was opened |

Status: `OPEN`, `DONE`, `FAILED`. A step fails when its read ends with an error or misses its condition.

## Progress file
`var/progress/<run id>.json`: run ID, status, plan steps with status, label and source ID of each item, used steps and
tokens, key of the last finished step. No question, search words, sender, subject or text.

## Settings

| Setting | Default |
|---|---|
| `app.llm.agent-model` | `upstage/solar-mini-4-5` |
| `app.run.max-tokens`, `app.run.max-cost` | 50000, 0.02 |
| `app.agent.max-steps` | 20 |
| `app.agent.max-parallel-reads`, `app.agent.max-reads-per-step` | 2, 5 |
| `app.agent.max-output-tokens` | 1500 |
| `app.agent.history-tokens`, `app.agent.compact-at` | 12000, 0.75 (0.70 to 0.80 accepted) |
| `app.agent.max-new-plans` | 2 |
| `app.agent.continue-for` | 23h |
| `app.agent.progress-dir` | `var/progress` |

The time limit stays `app.llm.run-limit` (140 s).
