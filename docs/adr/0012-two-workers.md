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
difference is that extra work. One run shows the size, not an average. The whole review with both workers: not yet (CDL-23).
