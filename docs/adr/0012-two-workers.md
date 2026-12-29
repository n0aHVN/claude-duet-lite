# 0012. Two fixed workers and a coordinator in code

Status: Accepted (2026-12-29)

## Context
A wide review reads many emails and events that do not depend on each other. One agent reads them one after the other in one context, and text of strangers from both sources meets there.

## Decision
- **Topology**: supervisor with two workers, Email and Calendar, one level deep. Each has its own context, tools and share of the budget. A worker cannot start another one.
- **The supervisor is code**, not a model: it writes the briefs, starts both, checks the findings and writes the report. A model only reads topic and period and pairs findings.
- Used only for requests with independent parts for both sources. The single agent stays the default.
- When email and calendar disagree, the report shows both with their dates. The user decides.

| Topology | Why not |
|---|---|
| Single agent | It stays the default and is the baseline of the comparison |
| A model as supervisor | More calls, and it could plan more workers; the two parts are always the same |
| Hierarchical | Made for much larger work |
| Handoff | Nobody would compare the two results |

## Prediction, written before any measurement
Compared with the single agent on the same five made-up reviews, with the same model:

| | Predicted factor | Why |
|---|---:|---|
| Tokens | **1.5** | Two sets of instructions and two extra calls (scope, pairs); less text is sent again, because each worker repeats only its own |
| Cost | 1.5 | Same model for nearly all calls |
| Time | 0.8 | Reads and steps of both sources run at the same time |

The course names about 15 times the tokens of **one chat turn**. Compared with one simple lookup, 10 to 15 times is expected here as well.
The measured values are added below and do not change this table.

## MCP and A2A

| | MCP | A2A |
|---|---|---|
| Connects | An agent with tools and data | An agent with another agent, often of another owner or vendor |
| Unit | One tool call with a schema | A task with states, messages and results |
| Finding each other | The client asks the server for its list of tools | An Agent Card says what an agent can do and how to reach it |
| Here | Every read of Gmail and Calendar | Not used: both workers are Java objects in the same process and are called directly |

What A2A would not change: the answer of another agent is untrusted input. Our workers are treated that way, although they are our own.

## Consequences
- A finding without a source that the worker really read is dropped and counted.
- A review may use 100,000 tokens instead of 50,000; the cost limit of 0.02 USD stays.
- A worker that failed is not repeated, because 140 seconds leave no time. The other half is shown as `PARTIAL`.
- If the measurement shows no benefit, that is reported, and CDL-28 decides whether the single agent takes over again.

## Measured
**One worker, CDL-21** (2026-12-29): one question about long made-up emails, `upstage/solar-mini-4-5`, one run.

| | Single agent | Email Worker | Factor |
|---|---:|---:|---:|
| Tokens | 27,650 | 12,680 | 0.46 |
| Cost in USD | 0.00053 | 0.00038 | 0.72 |

Both opened the same three emails and found the same facts. The agent also read the calendar, which the worker cannot do, so a part of the
difference is that extra work. One run shows the size, not an average. 

**Whole review, CDL-23** (2026-12-29): five made-up reviews, each once with both workers and once with the single agent, `upstage/solar-mini-4-5`,
same limits.

| Review | Workers: tokens, USD, s | Single agent: tokens, USD, s |
|---|---:|---:|
| Time moved | 9,542, 0.00027, 5.2 | 19,815, 0.00050, 8.0 |
| Other room, Vietnamese | 14,095, 0.00037, 7.2 | 42,060, 0.00063, 26.3 |
| Cancelled, no topic | 14,908, 0.00046, 5.0 | 8,858, 0.00027, 4.1 |
| Nothing differs | 11,493, 0.00036, 5.4 | 33,571, 0.00056, 10.3 |
| Two long emails | 10,205, 0.00035, 4.4 | 16,378, 0.00044, 6.4 |
| **Together** | **60,243, 0.00181, 27.2** | **120,682, 0.00240, 55.1** |

| | Predicted factor | Measured factor |
|---|---:|---:|
| Tokens | 1.5 | **0.50** |
| Cost | 1.5 | **0.75** |
| Time | 0.8 | **0.49** |

- **The prediction was wrong**: the workers need fewer tokens, not more. The agent sends its whole history again in each step, while a worker gets
  only its brief and its own items. Without a topic the workers can need more, because they open more emails.
- **Quality**: both named all four prepared differences in this run. The agent stopped once with `NO_PROGRESS`, after it had found the difference.
  The workers' report once called the place the same, although the email named no room.
- **Two earlier runs** with weaker wording of the comparison prompt gave token factors of 0.53 and 0.70. In the first, the report showed a difference
  of place that did not exist, and the agent called the moved meeting the same. In the second, the report called the moved meeting the same, one
  worker reached its step limit, and the agent once gave no answer. The prompt now says to compare only starts and only what both sides name; the
  moved meeting was then found in 6 of 6 tries.
- **Limits**: few runs, short made-up mailboxes, and the prompt was corrected with the same cases. The numbers show the size, not an average.
