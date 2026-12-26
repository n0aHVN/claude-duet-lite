# 0004. Custom Java agent harness

Status: Accepted (2026-12-23)

## Context
The project must show how loops, permissions, budgets and retries work.

## Decision
A small custom harness and OpenRouter HTTP client; no agent framework (Spring AI optional). The MCP Java SDK is used for tool transport.

## Comparison
Read in the official documentation on 2026-12-27.

| Criterion | This harness | [Claude Agent SDK](https://code.claude.com/docs/en/agent-sdk/overview) | [LangGraph](https://docs.langchain.com/oss/python/langgraph/persistence) |
|---|---|---|---|
| Language | Java, inside the backend | Python and TypeScript; other languages start the command line program | The pages that we read show Python; none names Java |
| Persistence | PostgreSQL: run, trace and sources today; every finished step with CDL-31. No email text is saved | A session file with prompts, tool calls and **results**, so also with email text | A snapshot of the state after each step; after an interruption the step starts again from its beginning, so its side effects must be repeatable |
| Approvals | Planned (CDL-17): bound to user, run, exact arguments and expiry | A callback for each tool call. The pages name no link to exact arguments and no expiry | The graph stops and waits for an answer without a time limit. The pages name no link to exact arguments |
| Tracing | Own `span` table; it never holds search words, senders or text | OpenTelemetry of the program that it starts; needs a collector | LangSmith, which needs an account; masking can be added |
| Isolation | Not needed for files or a shell, because no such tool exists. Three read tools, one fixed list | Permission rules and an optional sandbox for the shell; containers are up to us | Not described on these pages |

**Why our own:** a second runtime next to the Java backend would hold the Google access or call back for every read. Two of our
rules also need control that we would have to add anyway: no email text in saved state, and approvals bound to the exact action.
**What it costs:** we write, test and maintain the loop, and we have no ready-made resume.
**When to decide again:** the agent needs a shell, files or many more tools, or the backend moves to Python or TypeScript.

## The harness
```mermaid
flowchart TD
  M[Message] --> R[RunService and PolicyEngine: choose the path]
  R -->|SINGLE_AGENT| L[AgentLoop]
  L -->|history and tool list| O[Model]
  O -->|asks for reads| K[Checks: known label, repetition, values, limits]
  K --> T[ToolExecutor: permission and record] --> G[MCP server: Gmail, Calendar]
  G -->|result as data| L
  O -->|needs no more| F[Final answer as JSON]
  F --> E[Code checks the sources and chooses the status]
  B[RunBudget: steps, time, tokens, cost, branches] -.stops.-> L
  L & T -.-> D[(Trace)]
```

How a Skill gets into a run (built in CDL-13; the first run that uses it comes with CDL-16):

```mermaid
flowchart LR
  A[Start of the app] -->|found| B[SkillLibrary reads only name and description]
  B --> C{Who chooses?}
  C -->|workflow| D[Code names the Skill]
  C -->|free request| E[SkillSelector: the model chooses a name from the list, code checks it]
  D & E -->|loaded| F[SkillSession.load: the whole text goes into the prompt]
  F -->|run| G[The model follows it; every tool call still passes ToolExecutor]
  F --> H[More files of the Skill only when they are asked for]
```
A Skill holds instructions, never permissions. Found, chosen and loaded are recorded in the trace.

## Consequences
Behaviour is explicit, but we write and test the loop ourselves.
