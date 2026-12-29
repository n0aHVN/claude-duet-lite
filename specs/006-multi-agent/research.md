# Research: Multi-agent Review

## R1. Topology
- **Decision**: supervisor with two fixed workers. The supervisor is code, not an agent. See [ADR 0012](../../docs/adr/0012-two-workers.md).
- **Alternatives**: one agent (stays the default and the baseline), a supervisor model that plans its workers, handoff.

## R2. Where a brief comes from
- **Decision**: the model reads only topic, period and language from the request (`review-scope`, routing model). Code checks them,
  fills in the last 7 and next 7 days, and builds both briefs from a template.
- **Rationale**: a brief that code writes always has all seven parts and cannot carry an instruction of the request to a worker.
- **Alternatives**: new fields in `request-analysis`, which would need a new measurement of all routes; briefs written by a model.
- **Failure**: when the answer is invalid twice, the review ends as `STAGE_FAILED`. Guessing "no topic" would answer another question.

## R3. The first reads
- **Decision**: the brief names them and code runs them before the first model call. With a topic: one search over the period, at most 20
  emails. Without: one search for each day, newest first, 10 emails each. Calendar: one list for each day, at most 50 events in all.
- **Rationale**: the owner's rule of 10 per day must not depend on a model, and it saves a step. The tools already take a period and a
  maximum, so no connector changes for this.
- **Stop**: no further day when the list is larger than 15,000 tokens (estimate) or 30 seconds are over. The days left out are named. The Calendar
  Worker stops at 8,000 tokens, because its findings have to fit into a share of 20,000.

## R4. The loop of a worker
- **Decision**: one class `Worker` for both. After the first reads the model may ask for more reads (email: 6 steps, calendar: 3), then it
  writes its findings in a separate checked call. No plan, no Skill, no shortening of the history.
- **Calendar**: the loop runs only when some day was not listed completely. A list shows all of an event, so another read could find
  nothing new; one model call is saved, and a normal week does not end at the token limit.
- **Rationale**: the agent loop of spec 003 has a conversation, a plan and a question to the user, which a worker must not have.
- **Alternatives**: `AgentLoop` with switches for all of this, harder to read than a second small loop.
- **Size**: an opened email is given with its first 3,000 characters; 10 of them are about 10,000 tokens.

## R5. The period and the limits hold in code
- **Decision**: `from` and `to` of every read are cut to the period of the brief. Opening an 11th email, a 21st email with a topic or a
  repeated read is refused with a reason that the model gets.

## R6. Tools of a worker
- **Decision**: `ToolPolicy` gets the caller: `APP`, `EMAIL_WORKER`, `CALENDAR_WORKER`. A worker sees only its tools, and the executor refuses
  any other with `PERMISSION_DENIED` and records it.
- **Rationale**: hiding a tool is no protection, because a model can still name it.

## R7. Budget
- **Decision**: when code has selected a review, the budget of the run gets the limits of a review. Each worker gets a share that also
  counts in the run.

| | Steps | Tokens | Cost | Time |
|---|---:|---:|---:|---:|
| Whole review | 20 | 100,000 | 0.020 USD | 140 s |
| Email Worker | 6 | 60,000 | 0.012 USD | 60 s |
| Calendar Worker | 3 | 20,000 | 0.004 USD | 60 s |
| Reading the request, pairs | – | the rest | the rest | the rest |

- **Time**: a worker starts no new step after 45 s, and the orchestrator stops waiting after 60 s. Then the share is closed: the late
  answer is ignored and nothing of it is saved. 60 s stay for the last model call.
- **Enough budget** for the policy engine: at least 90,000 of the 100,000 tokens and 125 s are left after the analysis. The two shares
  take 80,000; 10,000 stay for scope and pairs.

## R8. Continue after an interruption
- **Decision**: saved steps get a scope, `email` or `calendar`, in their key, so that parallel workers cannot take each other's answers.
  When a read of one worker finds something else, only its later steps and those of the orchestrator are dropped.
- **Alternatives**: saving only whole workers, which asks again for answers that were finished (against FR-021).

## R9. Checking the findings
- **Decision**: the schema and the lengths get one correction. Sources and quotes get none: code drops the finding and counts why
  (`UNKNOWN_SOURCE`, `QUOTE_NOT_FOUND`). When all are dropped, the worker failed with `NO_EVIDENCE`.
- **Rationale**: a correction would invite the model to look for a source that fits.
- **Limit**: code proves that source and words exist, not that they mean what the finding says.

## R10. Who writes the report
- **Decision**: code. The model of `review-pairs` returns only labels of findings and fixed words (`AGREE`, `DISAGREE`; `TIME`, `PLACE`,
  `STATE`). Statements come from checked findings, times from the event itself.
- **Rationale**: a report written by a model would need a second evidence check, and text of an email could get into it as an instruction.
- **No pairs possible**: when the call fails or no budget is left, the report says that the two parts were not compared (`NOT_COMPARED`).

## R11. No repeat of a failed worker
- **Decision**: a worker that failed is reported, not started again. Temporary failures were already repeated by the model and Google calls.
- **Rationale**: the training program allows one repeat, but 140 s leave no time for it.

## R12. The lines in the chat
- **Decision**: they are read from the `span` rows of type `WORKER`, for a new answer and for a loaded conversation.
- **Alternatives**: a new table for four numbers.

## R13. The last change of an event
- **Decision**: the connector also asks Google for `updated`. The report shows it next to the time at which the email arrived.
- **Limit**: Google also changes it for small things, such as an answer of a guest. The report says "last changed", not "moved".

## R14. Models
- **Decision**: `review-scope` uses the routing model; `worker-step`, `worker-findings` and `review-pairs` use the agent model. All of them are
  private: only providers that keep no data. No new setting.

## R15. What is measured
- **Decision**: 5 made-up reviews, each once with workers and once with the single agent, same model, limits of a review for both. Table:
  tokens, cost, seconds, finished, prepared disagreement found. The prediction is in ADR 0012 and is not changed afterwards.
