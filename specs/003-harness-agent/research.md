# Research: Conversation, bounded agent, guardrails and resume

Facts about OpenRouter were read on 2026-12-26 from its public model list and its tool calling guide.

## R1. Who receives a message
- **Decision**: `ConversationService` checks the conversation, saves the message as a `run` and loads the context. Only then
  `RunService` asks the model, selects the path and ends the run.
- **Rationale**: ADR 0010. A run already is one message with its reply, so no message table is needed.
- **Alternatives considered**: loading the conversation inside `RequestAnalyzer` (the model step would own the state).

## R2. How the message is described
- **Decision**: prompt `request-analysis` v2, still one call. Six new fields: `relation`, `vague_reference`, `refers_to`,
  `details`, `present_state`, `source_clear` ([contract](contracts/request-analysis-v2.md)). v1 stays in the repository.
- **Rationale**: each rule of ADR 0010 needs one checkable value. Labels such as `S1` replace Google IDs, so the model can
  neither invent nor miscopy one.
- **Alternatives considered**: a second call that only resolves references (one more call for every message); a model that
  names the path directly (code has to decide).

## R3. Answering from the conversation
- **Decision**: the path `ANSWER_FROM_CONTEXT` uses the existing prompt `lookup-answer`, now v2, with the saved details as entries.
  Code writes the source lines and adds when the item was read. The new evidence rows keep the old time of reading.
- **Rationale**: same schema, same check of sources, right language, one short call and no call to Google.
- **Alternatives considered**: a text written by code (would need every language); a new prompt (would drift apart).

## R4. The model of the agent
- **Decision**: a new setting `app.llm.agent-model`, default `upstage/solar-mini-4-5`.
- **Rationale**: its only endpoint is `upstage/zdr`; it lists `tools`, `tool_choice`, `parallel_tool_calls` and
  `structured_outputs`; 0.03 and 0.12 US dollars per million input and output tokens. 50,000 tokens cost less than 0.006.
- **Result of the live test (2026-12-27)**, whole loop, made-up mailbox, five questions: 2 of 5 with the first prompts. An email of
  40 days ago was never found, because the model searched only the default 7 days and changed the words until the tokens ran out.
  After `from` became required, dates got their weekday and the prompt said when to stop: 5, 4 and 5 of 5. The one miss searched on
  for something that does not exist and ended as `NO_PROGRESS` instead of `NOT_FOUND`. A question costs 5,000 to 37,000 tokens and
  less than 0.0005 US dollars. So this model stays and the fallback is not needed.
  Fallback: `upstage/solar-pro4`, also with an endpoint that keeps nothing, 0.15 and 0.60; then the cost limit can be
  reached first.
- **Alternatives considered**: the free default model (no endpoint that keeps nothing, so it must not see email).

## R5. Asking for tools
- **Decision**: the loop sends the tool list with every request, `tool_choice` `auto`, `strict` schemas. The turns that may
  not read (plan, summary, answer) send `none`. No other value is possible in the code.
- **Rationale**: OpenRouter asks for the list in every request. `none` lets the same history end in a checked JSON answer.
- **Strict schemas**: strict mode wants every field required. `AgentTools` turns an optional field into a required one that
  may be `null` and removes the nulls again. `ToolDefinitions.check` still checks the values.
- **Checked live**: strict schemas with `null`, and a JSON schema together with the tool list, both work with this provider. The
  model sometimes writes `"null"` or an empty text instead of `null`; code treats both as not given.
- **Limit**: the model mostly asks for one read at a time, also when two do not depend on each other. Reads at the same time work
  and are tested with a fake model, but they save little time today.

## R6. Where the list comes from
- **Decision**: `McpToolClient.tools()`, reduced to the tools in `ToolPolicy`, which holds reason, risk and permission.
- **Rationale**: the host asks the server, as MCP intends; a tool that is not in the fixed list never reaches the model.

## R7. Items in the loop
- **Decision**: every email or event gets a label (`S1`, `S2`) for the whole run, also those known from the conversation. The
  model passes a label as `message_id`; code replaces it by the real ID. An unknown label is refused.
- **Rationale**: the agent can open only what it found or what this conversation knows.
- **Events**: there is no read for one event. A known event is read again with `calendar_list_events` for its own time, and
  is recognised by its ID.

## R8. How the loop ends with an answer
- **Decision**: when the model asks for no more reads, one more call returns JSON: `answered`, `partial`, `not_found` or
  `ask_user`, with labels as sources. `CheckedCall` checks it with one correction.
- **Rationale**: a free text cannot be checked. The hand-over to the user becomes a value instead of a guess about a sentence.
- **Alternatives considered**: tools named "finish" and "ask_user" (they would be actions without a permission question).

## R9. Budget
- **Decision**: `RunBudget` gets steps, tokens, cost and branches. `CheckedCall` and the loop charge every call to it and ask
  before each call whether the next one fits. Tokens before a call are estimated as the last reported size plus one token per
  3 new characters, plus the largest allowed answer (1,500 in the agent).
- **What counts as a step**: every answer of the model inside the agent: plan, turn, summary, final answer. The loop leaves
  one step for the final answer.
- **Cost**: known only after a call. The next call starts only if the cost so far plus the most expensive call so far fits.
  When a provider reports no cost, the token limit still holds.
- **Branches**: at most 2 reads run at the same time. More reads of one step wait their turn.
- **At a limit**: if the final answer still fits, the model writes the findings; otherwise code lists the sources that were
  read. Both name the limit.

## R10. No progress
- **Decision**: a read is a repetition when it is asked for the third time, or in the pattern A, B, A. The run stops when
  nothing new came since it was asked before. New means: an item not seen in this run, or an email opened for the first time.
- **Rationale**: opening an email again after a summary dropped it is useful once, not forever.

## R11. Which email counts
- **Decision**: `gmail_search_messages` gets `mailbox`: `received` (default), `sent` or `all`. Code adds `-in:sent -in:drafts`,
  `in:sent` or `-in:drafts`; spam and trash stay out. `lookup-arguments` gets the field in v2, together with the rule that a
  sender is not repeated as a keyword.
- **Limit**: Gmail marks an email to oneself as sent, so it is found only with `sent` or `all`.

## R12. Longer email text
- **Decision**: `gmail_get_message` returns up to 10,000 characters and `truncated`. Search previews and event descriptions stay
  at 500. A read whose result does not fit into the history space fails with `NO_SPACE`, and the model is told to open fewer.

## R13. Permissions
- **Decision**: `ToolPolicy` is a fixed list in code: tool, permission, reason, risk. `ToolExecutor` asks it first, for every
  caller. `ASK` ends the run as `WAITING_APPROVAL`. The span keeps `ALLOW`, `ASK` or `DENY`.
- **Alternatives considered**: a table in the database (a list that data can change is what this rule prevents); a check in
  the agent loop only (other callers would go around it).

## R14. Continuing a run
- **Decision**: replay. The run is executed again from the top; `StepLog` returns the saved result of each finished model call
  and repeats each finished read with its saved values. The start time of the run is its "now", so all values stay the same.
- **Rationale**: one mechanism for every path, no separate code for "where were we".
- **Interrupted**: status empty and not active in this process. `ActiveRuns` also lets only one request continue a run.
- **After an update**: each saved model call keeps the hash of its prompt. Another hash ends the run with a clear message.
- **Alternatives considered**: saving the history as a snapshot (would hold email text); a workflow engine (ADR 0004).

## R15. Time to continue
- **Decision**: a run can be continued for 23 hours after its last saved step. A job at the start of the app and once an hour
  ends older ones and deletes their steps. Disconnecting Google does the same at once.
- **Limit**: while the app is off nothing can be deleted; it happens at the next start.
- **Kept**: rows of steps that changed something. They hold a key and an ID, no text, and CDL-24 needs them after the approval.

## R16. Plan, history and progress file
- **Decision**: a plan has 1 to 5 typed steps (`SEARCH_EMAIL`, `OPEN_EMAIL`, `LIST_EVENTS`), each with a condition that code
  checks. A failed step causes a new plan, at most twice. Open steps do not block an answer that has its evidence.
- **History space**: 12,000 tokens, shortened from 75% (9,000). About two long emails fill it, and the limit of 50,000 tokens
  still leaves room for the summary and the answer. First old results are dropped, then the rest is summarised.
- **Progress file**: JSON in `var/progress/`, ignored by git, written after each step, deleted with the saved steps.

## R17. Which calls need a provider that keeps nothing
- **Decision**: `request_analysis`, `lookup_arguments`, `lookup_answer` and all agent prompts.
- **Rationale**: earlier replies can hold email text, and the first two now receive them.
