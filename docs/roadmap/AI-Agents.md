# AI Agents

> **Extracted from:** [roadmap-knowledge-flow.vercel.app](https://roadmap-knowledge-flow.vercel.app/#ai-agents-overview)  
> **Original source:** The Production Cheatsheets — AI Agents, by PracticAI (practicai.tech)

## Contents

- [AI Agents](#ai-agents)
  - [Contents](#contents)
  - [Overview](#overview)
      - [How to read this map](#how-to-read-this-map)
      - [Core rules across all topics](#core-rules-across-all-topics)
      - [Notes on the map](#notes-on-the-map)
  - [I · Foundations](#i--foundations)
    - [01 · What an agent is: the autonomy dial](#01--what-an-agent-is-the-autonomy-dial)
      - [Autonomy levels](#autonomy-levels)
      - [Build an agent when](#build-an-agent-when)
      - [Do not build an agent when](#do-not-build-an-agent-when)
      - [Rule of thumb](#rule-of-thumb)
    - [02 · The agent loop](#02--the-agent-loop)
      - [Stop conditions (start with)](#stop-conditions-start-with)
      - [ReAct, then and now](#react-then-and-now)
      - [Pitfall](#pitfall)
    - [03 · Tool calling mechanics](#03--tool-calling-mechanics)
      - [Rules of the contract](#rules-of-the-contract)
      - [tool\_choice](#tool_choice)
    - [04 · Designing tools](#04--designing-tools)
    - [05 · Context engineering](#05--context-engineering)
  - [II · Reasoning \& memory](#ii--reasoning--memory)
    - [06 · Planning \& task decomposition (plan-and-execute)](#06--planning--task-decomposition-plan-and-execute)
      - [Approaches (cost)](#approaches-cost)
      - [Rule of thumb](#rule-of-thumb-1)
    - [07 · Reflection \& verification](#07--reflection--verification)
      - [Verifier strength (strongest first)](#verifier-strength-strongest-first)
      - [Verifiers and signals](#verifiers-and-signals)
      - [Pitfall and tip](#pitfall-and-tip)
    - [08 · Memory: write path and read path](#08--memory-write-path-and-read-path)
      - [Memory types](#memory-types)
      - [Write-path rules](#write-path-rules)
      - [Security](#security)
    - [09 · State, checkpoints \& durable execution](#09--state-checkpoints--durable-execution)
      - [What to persist](#what-to-persist)
      - [Rules for steps](#rules-for-steps)
      - [Options](#options)
      - [Pitfall](#pitfall-1)
  - [III · Agent patterns](#iii--agent-patterns)
    - [10 · Prompt chaining \& routing](#10--prompt-chaining--routing)
      - [Prompt chaining](#prompt-chaining)
      - [Routing](#routing)
      - [Router types](#router-types)
    - [11 · Parallelisation \& orchestrator-workers](#11--parallelisation--orchestrator-workers)
      - [Variants](#variants)
      - [Rule of thumb](#rule-of-thumb-2)
      - [Pitfall](#pitfall-2)
    - [12 · Evaluator-optimizer](#12--evaluator-optimizer)
      - [Good fit](#good-fit)
      - [Poor fit](#poor-fit)
      - [Example run (from the PDF)](#example-run-from-the-pdf)
    - [13 · Multi-agent](#13--multi-agent)
    - [14 · Agent-to-agent: A2A task lifecycle](#14--agent-to-agent-a2a-task-lifecycle)
      - [MCP vs A2A](#mcp-vs-a2a)
      - [In-process options](#in-process-options)
      - [Security](#security-1)
  - [IV · Specialised agents](#iv--specialised-agents)
    - [15 · Coding agents](#15--coding-agents)
      - [Edit formats](#edit-formats)
      - [Practice](#practice)
      - [Security](#security-2)
    - [16 · Computer-use \& browser agents](#16--computer-use--browser-agents)
      - [Interfaces](#interfaces)
      - [Practice](#practice-1)
    - [17 · Research agents \& agentic RAG](#17--research-agents--agentic-rag)
      - [Design defaults](#design-defaults)
      - [Agentic vs classic RAG](#agentic-vs-classic-rag)
      - [Pitfall and security](#pitfall-and-security)
  - [V–VI · Building \& production](#vvi--building--production)
    - [18 · Framework landscape](#18--framework-landscape)

---

## Overview

**AI Agents · The Production Cheatsheet — knowledge flow** · [web page](https://roadmap-knowledge-flow.vercel.app/#ai-agents-overview)

```mermaid
flowchart TB
  subgraph lane1["I · Foundations"]
    n_t01["<b>01 What an agent is</b><br/>autonomy is a dial"]
    n_t02["<b>02 The agent loop</b><br/>observe, think, act, stop"]
    n_t03["<b>03 Tool calling</b><br/>tool_use ↔ tool_result"]
    n_t04["<b>04 Designing tools</b><br/>one tool per intent"]
    n_t05["<b>05 Context engineering</b><br/>tokens are a budget"]
  end
  subgraph lane2["II · Reasoning &amp; memory"]
    n_t06["<b>06 Planning</b><br/>plan-and-execute"]
    n_t07["<b>07 Reflection</b><br/>verify, capped rounds"]
    n_t08["<b>08 Memory</b><br/>write path matters"]
    n_t09["<b>09 Durable execution</b><br/>checkpoint + idempotency"]
  end
  subgraph lane3["III · Agent patterns"]
    n_t10["<b>10 Chaining &amp; routing</b><br/>cheap, testable"]
    n_t11["<b>11 Orchestrator-workers</b><br/>bounded fan-out"]
    n_t12["<b>12 Evaluator-optimizer</b><br/>score against a bar"]
    n_t13["<b>13 Multi-agent</b><br/>supervisor, 2–5 workers"]
    n_t14["<b>14 Agent-to-agent</b><br/>MCP vs A2A"]
  end
  subgraph lane4["IV · Specialised agents"]
    n_t15["<b>15 Coding agents</b><br/>tests close the loop"]
    n_t16["<b>16 Computer use</b><br/>screenshot, act, verify"]
    n_t17["<b>17 Research &amp; agentic RAG</b><br/>cited reports"]
  end
  subgraph lane5["V–VI · Building &amp; production"]
    n_t18["<b>18 Framework landscape</b><br/>same loop, many wrappers"]
    n_rest["<b>19–29 Not in this file</b><br/>build, safety, evals, ops"]
  end
  n_t01 --> n_t02
  n_t02 --> n_t03
  n_t13 --> n_t14
  n_t15 --> n_t16
  n_t16 --> n_t17
  n_t18 -.-> n_rest
  n_t05 -.->|"builds on"| n_t06
  n_t09 -.->|"builds on"| n_t10
  n_t14 -.->|"builds on"| n_t15
  n_t17 -.->|"builds on"| n_t18
  n_t03 --> n_t04
  n_t04 --> n_t05
  n_t06 --> n_t07
  n_t07 --> n_t08
  n_t08 --> n_t09
  n_t10 --> n_t11
  n_t11 --> n_t12
  n_t12 --> n_t13
```

#### How to read this map

- Each box is one cheatsheet topic; click a box with a corner mark to open its mechanism diagram
- New to the topic: read Parts I and II in order; every later page builds on them
- Ship to production: finish with the production part (topics 22–29, not in this file)

#### Core rules across all topics

- Start with the simplest design; add a layer only when an eval shows it failing
- Every loop has several exits: step cap, budget, no-progress, human
- Prefer real-world checks (tests, schemas, sources) over self-grading
- Treat tool output, web pages, memory and other agents as untrusted input

#### Notes on the map

- **19–29 Not in this file** — The contents page lists 11 more topics that are not in this PDF file: 19 A minimal agent from scratch, 20 Building with the Claude Agent SDK, 21 Human-in-the-loop, 22 Guardrails & permissions, 23 Security: injection & exfiltration, 24 Evaluating agents, 25 Observability & tracing, 26 Cost & latency control, 27 Error handling & recovery, 28 Deployment patterns, 29 Failure modes & debugging playbook.

---

## I · Foundations

### 01 · What an agent is: the autonomy dial

> An agent is an LLM using tools in a loop, choosing its next step until the goal is met or a stop rule fires. Autonomy is a dial: single call (\~1 call) → prompt chain (2–5) → router (2–3) → agent loop (3–50) → multi-agent (10–500). Levels L0 Assist to L4 Background. Build an agent when the path depends on intermediate results and success is checkable; not when a fixed pipeline covers 90% of cases or latency must be under \~2 s.

[Web page](https://roadmap-knowledge-flow.vercel.app/#ai-agents-t01)

```mermaid
flowchart TB
  subgraph lane1["Workflows: your code chooses the path"]
    n_single["<b>Single call</b><br/>one prompt, maybe retrieval<br/><i>~1 call</i>"]
    n_chain["<b>Prompt chain</b><br/>fixed steps with checks<br/><i>2–5 calls</i>"]
    n_router["<b>Router</b><br/>classify, then fixed handler<br/><i>2–3 calls</i>"]
  end
  subgraph lane2["Agents: the model chooses"]
    n_loop["<b>Agent loop</b><br/>LLM picks tools until done<br/><i>3–50 calls</i>"]
    n_multi["<b>Multi-agent</b><br/>agents delegate to agents<br/><i>10–500 calls</i>"]
  end
  n_single ==>|"eval shows failure"| n_chain
  n_chain ==>|"eval shows failure"| n_router
  n_router ==>|"path unpredictable"| n_loop
  n_loop ==>|"breadth needed"| n_multi
```

#### Autonomy levels

- L0 Assist: human does the work
- L1 Workflow: code decides, human designs the path
- L2 Tool agent: model in a short loop, human approves risky actions
- L3 Task agent: long loop in a sandbox, human reviews the PR
- L4 Background: event-triggered, human audits outcomes

#### Build an agent when

- The path depends on intermediate results
- Success is checkable; errors are cheap to detect and undo
- The task pays for 10–100x tokens

#### Do not build an agent when

- A fixed pipeline covers 90% of cases
- Latency budget is under \~2 s
- Actions are irreversible and unreviewed, or there is no eval set

#### Rule of thumb

- Start with one well-prompted call plus retrieval; add a chain, router, then loop only when an eval shows the simpler design failing

### 02 · The agent loop

> Every agent is the same loop: observe (goal + context + results) → think → done? → act (tool call) → environment → append result → next turn. A production loop needs several exits: final answer, step cap (15 chat, 100+ background), budget (e.g. $0.50), wall clock, no progress (same call 3 times), escalate to a human, fatal error.

[Web page](https://roadmap-knowledge-flow.vercel.app/#ai-agents-t02)

```mermaid
flowchart LR
  subgraph lane1["Decide"]
    n_observe["<b>Observe</b><br/>goal + context + results"]
    n_think["<b>Think (LLM)</b><br/>reason, pick next action"]
    n_done["<b>Done?</b><br/>check stop rules"]
  end
  subgraph lane2["Act and observe"]
    n_append["<b>Append result</b><br/>observation into context"]
    n_env["<b>Environment</b><br/>tool runs, state changes"]
    n_act["<b>Act</b><br/>emit a tool call"]
  end
  subgraph lane3["Ways to stop"]
    n_stopped["<b>Stop</b><br/>answer · step cap · budget · human · no progress · fatal"]
  end
  n_observe --> n_think
  n_think --> n_done
  n_done ==>|"yes"| n_stopped
  n_done -->|"no: keep going"| n_act
  n_act --> n_env
  n_env --> n_append
  n_append -.->|"next turn"| n_observe
```

#### Stop conditions (start with)

- Natural finish: no tool call in the reply
- Step cap: 15 chat, 100+ background
- Budget: per task, e.g. $0.50; wall clock 60 s chat, 30 min jobs
- No progress: same call + args 3 times
- Escalate: ask_human or policy hit

#### ReAct, then and now

- ReAct (2022) parsed Thought/Action/Observation text with regex
- Today: native tool calling; reasoning lives in thinking blocks; code never parses free text

#### Pitfall

- A loop whose only exit is "the model says it is done" spins until a timeout or your bill stops it

### 03 · Tool calling mechanics

> The model never runs anything: it returns tool_use blocks; your code executes them and sends tool_result blocks with the same ids in the next message. Return all parallel results together. Tool failures are observations with is_error, not exceptions. tool_choice: auto, any, tool + name, none, parallel off.

[Web page](https://roadmap-knowledge-flow.vercel.app/#ai-agents-t03)

```mermaid
sequenceDiagram
  participant app as Your app<br/>(harness)
  participant model as Model API<br/>(never runs anything)
  participant tools as Tools<br/>(your code executes)
  Note over app,tools: PHASE — Model requests tools
  app->>model: ① messages + tools[] (JSON Schema)
  model-->>app: ② stop_reason: tool_use, 2 tool_use blocks
  Note over app,tools: PHASE — Run tools
  app->>tools: ③ run both calls concurrently
  Note over app,tools: validate inputs against the schema first
  tools-->>app: ④ result A, error B (timeout)
  Note over app,tools: PHASE — Return results
  app->>model: ⑤ tool_result x2, same ids, is_error on B
  Note over app,model: errors are observations, not exceptions
  model-->>app: ⑥ stop_reason: end_turn, final text
```

#### Rules of the contract

- Every tool_use needs a matching tool_result (same id) in the very next user message
- Return all parallel results together in one user message
- Tool failures: set is_error with an actionable message; only harness bugs raise
- Validate inputs before executing; use strict schema mode where offered

#### tool_choice

- auto (default): model decides — normal turns
- any: must call some tool — steps that must act
- tool + name: forced structured extraction
- none: text only — final summary turn
- parallel off: one call per turn — order-sensitive or rate-limited tools

### 04 · Designing tools

> Tools are the agent's user interface. Match one tool to one user intent (not list_rows/get_cell, not run_sql). Clear verb_noun names, descriptions as prompts, unambiguous params with enums, token-efficient output (4,800 → 180 tokens), natural identifiers, actionable errors, idempotency keys, 10–20 tools per agent. Test on 20–50 realistic tasks and rewrite descriptions.

*one tool per intent. The site has only this summary for the topic; there is no detail page.*

### 05 · Context engineering

> Context engineering chooses everything the model sees each turn; agents fail more from bad context than weak models. Context rot degrades recall long before the limit. Techniques: compaction at \~70–80% full, tool-result clearing, just-in-time retrieval, structured notes (NOTES.md), sub-agent isolation (1–2k summaries), stable prefix for prompt caching, tool search. Write the system prompt at the right altitude.

*tokens are a budget. The site has only this summary for the topic; there is no detail page.*

---

## II · Reasoning & memory

### 06 · Planning & task decomposition (plan-and-execute)

> A plan written outside the model keeps long tasks on track. Plan-and-execute: a strong planner writes typed steps with done_when; a cheaper executor runs each; a check marks done or triggers a replan. Approaches range from implicit ReAct (low cost) to tree search (very high).

[Web page](https://roadmap-knowledge-flow.vercel.app/#ai-agents-t06)

```mermaid
flowchart TB
  subgraph lane1["Plan and execute"]
    n_task["<b>Task</b><br/>user goal"]
    n_planner["<b>Planner</b><br/>strong model"]
    n_plan["<b>Plan (state)</b><br/>typed steps with done_when"]
    n_executor["<b>Executor</b><br/>ReAct loop, cheaper model"]
    n_check["<b>Check</b><br/>done_when met?"]
    n_finished["<b>Plan complete</b><br/>all steps done"]
  end
  subgraph lane2["Replan"]
    n_revise["<b>Replan</b><br/>step failed, new facts, or finished early"]
  end
  n_task --> n_planner
  n_planner -->|"writes steps"| n_plan
  n_plan -->|"next step"| n_executor
  n_executor --> n_check
  n_check ==>|"all done"| n_finished
  n_check -.->|"ok: mark step done"| n_plan
  n_check -.->|"failed"| n_revise
  n_revise -.->|"revise plan"| n_planner
```

#### Approaches (cost)

- Implicit ReAct: one step at a time; short tasks under \~10 steps (low)
- Todo list tool: checklist re-read; coding, multi-file work (low)
- Plan-and-execute: long tasks, cheap executor (medium)
- Hierarchical: sub-goals to sub-agents; research, big refactors (high)
- Search (ToT, LATS): branch, score, backtrack; puzzles, offline jobs (very high)

#### Rule of thumb

- Give each step a done_when test the executor can verify; vague steps make agents never finish or finish early

### 07 · Reflection & verification

> Generate → verify → pass? with a round cap (max 3), then escalate to a human. Prefer checks grounded in the real world: deterministic tests and schemas beat reference answers, which beat a separate judge, which beats self-critique. Feed back specific failures.

[Web page](https://roadmap-knowledge-flow.vercel.app/#ai-agents-t07)

```mermaid
flowchart LR
  subgraph lane1["Verify loop"]
    n_generate["<b>Generate</b><br/>draft or action"]
    n_verify["<b>Verify</b><br/>tests, schema, citations"]
    n_pass["<b>Pass?</b><br/>problem list empty"]
    n_ret["<b>Return</b><br/>ship the draft"]
  end
  subgraph lane2["Escalation"]
    n_human["<b>NeedsHuman</b><br/>never ship a failed draft"]
  end
  n_generate --> n_verify
  n_verify --> n_pass
  n_pass ==>|"yes"| n_ret
  n_pass -.->|"no: specific critique, max 3 rounds"| n_generate
  n_pass -.->|"rounds exhausted"| n_human
```

#### Verifier strength (strongest first)

- Deterministic: tests, schema, linter, execution
- Reference-based: compare to a known answer
- Separate judge: other model + rubric
- Self-critique: same model, same context (weakest)

#### Verifiers and signals

- Execute it → ground truth
- Schema/type check → structure
- Rule check → policy (PII, domains, citations)
- Re-read the source → faithfulness
- LLM judge → quality (3–5 criteria, different model)
- Read-back → state; self-consistency → uncertainty; human → everything else

#### Pitfall and tip

- Unbounded reflection oscillates: cap rounds, stop if the problem list stops shrinking
- Feed back specific failures (test, assertion, line), not "try again"

### 08 · Memory: write path and read path

> LLMs are stateless. Working and short-term memory live in the prompt; semantic, episodic and procedural memory live in stores the agent reads and writes through tools, scoped per tenant and user. Most bugs are write-path bugs: extract after the turn, update instead of append, timestamp, expire. Memory is an attack persistence channel.

[Web page](https://roadmap-knowledge-flow.vercel.app/#ai-agents-t08)

```mermaid
flowchart LR
  subgraph lane1["In the prompt (lost when the session ends)"]
    n_working["<b>Working memory</b><br/>the context window"]
    n_short["<b>Short-term</b><br/>thread, scratchpad, plan"]
  end
  subgraph lane2["Write path"]
    n_extract["<b>Extract + dedupe</b><br/>after the turn or background job"]
  end
  subgraph lane3["Long-term stores (outside the model)"]
    n_semantic["<b>Semantic</b><br/>facts, preferences, profiles"]
    n_episodic["<b>Episodic</b><br/>past runs, outcomes"]
    n_procedural["<b>Procedural</b><br/>instructions, skills, prompts"]
  end
  n_working -->|"every step"| n_short
  n_short -->|"write"| n_extract
  n_extract -->|"fact learned"| n_semantic
  n_extract -.->|"end of run"| n_episodic
  n_extract -.->|"after review"| n_procedural
  n_procedural ==>|"recall on demand"| n_working
```

#### Memory types

- Working: current prompt, every turn
- Short-term: checkpointer (Postgres, Redis), every step
- Semantic: KV/document + vector index, when a fact changes
- Episodic: vector index over run summaries, end of run
- Procedural: prompt files, skills folder, after review

#### Write-path rules

- Extract after the turn so writes add no latency
- Update instead of append ("moved to Berlin" replaces the old city)
- Timestamp + source run; expire or re-confirm old facts
- Memory tools remember/recall, scoped by tenant + user namespace

#### Security

- Memory is a persistence channel for attacks: validate writes, store provenance, let users view and delete, never store credentials

### 09 · State, checkpoints & durable execution

> Persist state after every step so a run resumes where it stopped, and make every side effect idempotent (key = run_id:step). Replay completed steps from the log, never re-sample the model. Options: LangGraph checkpointers, Temporal, Restate/DBOS/Inngest, Agent SDK sessions.

[Web page](https://roadmap-knowledge-flow.vercel.app/#ai-agents-t09)

```mermaid
flowchart TB
  subgraph lane1["Run with a checkpoint after every step"]
    n_plan["<b>plan</b>"]
    n_search["<b>search</b>"]
    n_fetch["<b>fetch</b>"]
    n_charge["<b>charge card</b><br/>key = run_id:step4"]
    n_email["<b>email</b>"]
    n_report["<b>report</b>"]
  end
  subgraph lane2["Crash and resume"]
    n_dies["<b>Worker dies</b><br/>deploy, timeout, rate limit"]
    n_resume["<b>Resume at step 4</b><br/>replay log, same key: no double charge"]
  end
  n_plan -->|"checkpoint"| n_search
  n_search -->|"checkpoint"| n_fetch
  n_fetch -->|"checkpoint"| n_charge
  n_charge --> n_email
  n_email --> n_report
  n_charge -.->|"crash"| n_dies
  n_dies -->|"restart"| n_resume
  n_resume ==>|"idempotent retry"| n_charge
```

#### What to persist

- Messages and tool results (the transcript)
- Plan/todo state and step counters
- Outputs of every side-effecting call
- Budget spent, model and prompt versions
- Pending approvals (the run is paused, not dead)

#### Rules for steps

- Deterministic replay: LLM and tool calls inside recorded steps
- Idempotency keys on every write: run id + step
- Per-step timeouts; retries with backoff in the runtime, not the prompt

#### Options

- LangGraph checkpointers: snapshot per graph step
- Temporal: workflow + activities, event history
- Restate, DBOS, Inngest: durable functions/steps
- Agent SDK sessions: resume the transcript, not side effects

#### Pitfall

- On replay a completed LLM step must return its recorded output; a fresh sample takes a different branch

---

## III · Agent patterns

### 10 · Prompt chaining & routing

> The two simplest patterns: a prompt chain splits a task into fixed steps with code gates between calls; a router classifies input and sends it to a specialised handler, always with an other/unsure route (confidence below 0.7 goes to a human). Router types: rules (\~0 ms), embeddings (5–20 ms), small LLM (200–600 ms).

[Web page](https://roadmap-knowledge-flow.vercel.app/#ai-agents-t10)

```mermaid
flowchart LR
  subgraph lane1["Prompt chain with a gate"]
    n_outline["<b>Outline</b>"]
    n_gate["<b>Gate</b><br/>code check"]
    n_draft["<b>Draft</b>"]
    n_polish["<b>Polish</b>"]
  end
  subgraph lane2["Router"]
    n_classify["<b>Classify</b><br/>small model"]
    n_billing["<b>Billing</b><br/>Haiku + KB"]
  end
  subgraph lane3["Route: tech"]
    n_tech["<b>Tech issue</b><br/>agent + tools"]
  end
  subgraph lane4["Route: refund"]
    n_refund["<b>Refund</b><br/>workflow + approval"]
  end
  subgraph lane5["Route: other"]
    n_other["<b>Other</b><br/>human queue"]
  end
  n_outline --> n_gate
  n_gate ==>|"pass"| n_draft
  n_draft --> n_polish
  n_gate -.->|"fail: regenerate"| n_outline
  n_classify -->|"billing"| n_billing
  n_classify -->|"tech"| n_tech
  n_classify -->|"refund"| n_refund
  n_classify -.->|"confidence below 0.7"| n_other
```

#### Prompt chaining

- Use when a task splits into fixed subtasks
- Insert programmatic gates: schema, length, keyword checks
- Each step gets its own prompt, model and eval

#### Routing

- Use when inputs fall into distinct categories
- Route on intent, difficulty (small vs large model) or risk (auto vs human)
- Always include an other/unsure route; never force a guess

#### Router types

- Rules/regex: \~0 ms, obvious signals
- Embedding classifier: 5–20 ms, many labelled examples
- Small LLM: 200–600 ms, fuzzy intents

### 11 · Parallelisation & orchestrator-workers

> Run independent subtasks concurrently, each with its own clean context, and combine compact 1–2k-token summaries. Variants: sectioning, voting, orchestrator-workers (LLM splits at runtime), map-reduce. Bound fan-out with a semaphore and timeouts; serialise writes to shared state.

[Web page](https://roadmap-knowledge-flow.vercel.app/#ai-agents-t11)

```mermaid
flowchart LR
  subgraph lane1["Fan-out"]
    n_orch["<b>Orchestrator</b><br/>splits the task at runtime"]
    n_auth["<b>Worker: auth module</b><br/>own context + tools"]
    n_synth["<b>Synthesise</b><br/>merge, dedupe, resolve conflicts"]
    n_result["<b>Result</b>"]
  end
  subgraph lane2["Worker"]
    n_billing["<b>Worker: billing module</b>"]
  end
  subgraph lane3["Worker"]
    n_docs["<b>Worker: API docs</b>"]
  end
  subgraph lane4["Worker (as needed)"]
    n_workerN["<b>Worker N</b><br/>bounded by semaphore"]
  end
  n_orch -->|"fan-out"| n_auth
  n_auth -->|"summary"| n_synth
  n_synth ==> n_result
  n_orch --> n_billing
  n_orch --> n_docs
  n_orch -.-> n_workerN
  n_billing -->|"summary"| n_synth
  n_docs -->|"summary"| n_synth
  n_workerN -.->|"summary"| n_synth
```

#### Variants

- Sectioning: your code, fixed split
- Voting: same task, N samples
- Orchestrator-workers: LLM decides the split per task
- Map-reduce: code over data items

#### Rule of thumb

- Workers return 1–2k-token summaries, not raw transcripts
- Bounded fan-out: semaphore limit 5, per-worker timeout, report failed subtasks to the synthesiser

#### Pitfall

- Workers that write shared state conflict: parallelise reads, serialise or partition writes

### 12 · Evaluator-optimizer

> One model drafts, another scores against explicit criteria and explains fixes; repeat until the bar (e.g. 0.8) is met, 4 rounds pass, or gains flatten. Keep the best draft, not the last. Use when you can state what good looks like better than you can produce it.

[Web page](https://roadmap-knowledge-flow.vercel.app/#ai-agents-t12)

```mermaid
flowchart LR
  subgraph lane1["Capped generate–evaluate loop"]
    n_gen["<b>Generator</b><br/>writes / revises"]
    n_evaluator["<b>Evaluator</b><br/>rubric + scores"]
    n_bar["<b>Score ≥ 0.8?</b><br/>or 4 rounds, or gain flattens"]
    n_ship["<b>Ship best draft</b><br/>best, not last"]
  end
  n_gen -->|"draft v_n"| n_evaluator
  n_evaluator --> n_bar
  n_bar ==>|"yes"| n_ship
  n_bar -.->|"no: scores + critique"| n_gen
```

#### Good fit

- Translation, tone or style matching
- Search: "is this enough evidence?"
- SQL or code where tests or EXPLAIN give signal
- A clear rubric a human would also apply

#### Poor fit

- No articulable criteria ("make it better")
- Evaluator weaker than the generator
- Latency-critical paths (2 calls per round)
- First drafts already pass 95% of the time

#### Example run (from the PDF)

- Scores per round: 0.52 → 0.68 → 0.83 → 0.84 against a 0.8 bar
- Calibrate the evaluator against 30–50 human ratings; use a different, often stronger, model

### 13 · Multi-agent

> Several agents with separate contexts cover more ground at a steep token cost (\~15x a chat). Topologies: supervisor (2–5 workers, most common), hierarchical (supervisors of supervisors), handoffs/swarm (active agent passes control). Worth it when subtasks are independent and read-heavy or need different tools; avoid when steps depend tightly or share context. A sub-agent is just a tool.

*supervisor, 2–5 workers. The site has only this summary for the topic; there is no detail page.*

### 14 · Agent-to-agent: A2A task lifecycle

> MCP standardises agent-to-tool; A2A standardises agent-to-agent with tasks (submitted → working → completed, plus input-required, auth-required, failed, canceled, rejected) and Agent Cards. Inside one system, agent-as-tool, handoffs and shared state are simpler. Treat every agent message as untrusted input.

[Web page](https://roadmap-knowledge-flow.vercel.app/#ai-agents-t14)

```mermaid
flowchart LR
  n_submitted(["<b>submitted</b><br/>SendMessage"])
  n_working(["<b>working</b><br/>stream status + artifacts"])
  n_input(["<b>input-required</b><br/>needs caller input"])
  n_auth(["<b>auth-required</b><br/>pauses for auth"])
  n_completed(["<b>completed</b><br/>artifacts returned"])
  n_failed(["<b>failed</b>"])
  n_canceled(["<b>canceled</b>"])
  n_rejected(["<b>rejected</b>"])
  start(( )) --> n_submitted
  n_submitted ==>|"accepted"| n_working
  n_working ==>|"done"| n_completed
  n_working -->|"ask caller"| n_input
  n_input -->|"input sent"| n_working
  n_working -.->|"needs auth"| n_auth
  n_auth -->|"authorised"| n_working
  n_working -.->|"error"| n_failed
  n_working -.->|"cancel"| n_canceled
  n_submitted -.->|"refused"| n_rejected
```

#### MCP vs A2A

- MCP connects an agent to tools and data; A2A connects agent to agent across teams or vendors
- MCP unit: tool call, resource, prompt; A2A unit: a task with lifecycle, messages, artifacts
- Discovery: tools/list vs Agent Card at /.well-known/agent-card.json
- Duration: seconds vs seconds to days with streaming
- Transport: stdio, Streamable HTTP vs JSON-RPC, gRPC, HTTP+JSON

#### In-process options

- Agent as tool: caller keeps control
- **Handoff:** transfer conversation and control
- Shared state or blackboard/queue
- A2A only at organisational, vendor or runtime boundaries

#### Security

- Treat every agent message as untrusted input; authenticate agents, scope requests, never forward secrets

---

## IV · Specialised agents

### 15 · Coding agents

> Coding suits agents: text environment, test-checkable work, reviewable diffs. Loop in a sandbox: gather context → plan → edit (search/replace) → verify with tests → deliver a PR, with a human reviewing the diff and CI before merge. Block destructive commands in a pre-tool hook.

[Web page](https://roadmap-knowledge-flow.vercel.app/#ai-agents-t15)

```mermaid
flowchart TB
  subgraph lane1["Sandbox: container or VM, no prod credentials, egress allow-list, CPU/time limits"]
    n_gather["<b>Gather context</b><br/>AGENTS.md, grep, glob, read"]
    n_plan["<b>Plan</b><br/>todo list, files to touch"]
    n_edit["<b>Edit</b><br/>str_replace or patch, small diffs"]
    n_verify["<b>Verify</b><br/>tests, types, lint"]
    n_deliver["<b>Deliver</b><br/>commit, PR, summary"]
  end
  subgraph lane2["Human gate"]
    n_review["<b>Review diff + CI</b><br/>agent never pushes to main"]
  end
  n_gather --> n_plan
  n_plan --> n_edit
  n_edit --> n_verify
  n_verify ==>|"green"| n_deliver
  n_verify -.->|"test output is the feedback"| n_edit
  n_deliver -.->|"PR"| n_review
```

#### Edit formats

- Whole file: simple, slow, risks silent deletions
- Search/replace: old_str must match exactly once — the common default
- Unified diff/patch: compact, needs fuzzy apply
- Semantic (AST) edit: precise, language-specific

#### Practice

- Put build, test and style commands in AGENTS.md / CLAUDE.md
- Search with grep and glob; skip code embeddings until needed
- Ask for a failing test first when fixing bugs
- Benchmarks: SWE-bench, Terminal-Bench — your own repo tasks matter more

#### Security

- Block destructive commands (rm -rf /, git push --force) in a pre-tool hook, not the prompt

### 16 · Computer-use & browser agents

> With no API, an agent operates the UI: screenshot → vision model → one action → execute → verify with a fresh screenshot. Prefer API/MCP, then DOM/accessibility tree, then pixels; hybrid is most robust. Pause for a human at logins, CAPTCHAs, payments and final submits.

[Web page](https://roadmap-knowledge-flow.vercel.app/#ai-agents-t16)

```mermaid
flowchart TB
  subgraph lane1["Perception–action loop"]
    n_shot["<b>Screenshot</b><br/>1280x800 + a11y tree / DOM"]
    n_vision["<b>Vision model</b><br/>where am I, what next"]
    n_action["<b>Action</b><br/>click, type, scroll, key, wait"]
    n_exec["<b>Execute</b><br/>browser / VM, wait for settle"]
    n_verify["<b>Verify</b><br/>new screenshot, change happened?"]
    n_done["<b>Done</b><br/>or action budget spent"]
  end
  subgraph lane2["Human pause"]
    n_pause["<b>Ask a human</b><br/>logins, CAPTCHAs, payments, final submits"]
  end
  n_shot -->|"pixels + text"| n_vision
  n_vision --> n_action
  n_action --> n_exec
  n_exec --> n_verify
  n_verify ==>|"goal met"| n_done
  n_verify -.->|"next observation"| n_shot
  n_action -.->|"sensitive step"| n_pause
```

#### Interfaces

- Direct API / MCP: fast, high robustness — always prefer it
- DOM / accessibility tree: medium speed; act on element refs
- Screenshots + coordinates: slow; canvas, desktop, legacy UIs
- Hybrid: read via DOM, fall back to vision — highest robustness

#### Practice

- Fixed viewport and zoom; scale coordinates if you resize
- Wait for the page to settle; most failures are timing
- Isolated browser profile; page text is untrusted input

### 17 · Research agents & agentic RAG

> A lead agent splits a question into sub-questions, fans out to search sub-agents (search, read, compress), checks for gaps, loops until evidence is enough, then writes a cited report. Agentic RAG lets the model rewrite queries and pick indexes. Cap searches; fetched pages are untrusted.

[Web page](https://roadmap-knowledge-flow.vercel.app/#ai-agents-t17)

```mermaid
flowchart LR
  subgraph lane1["Lead agent"]
    n_question["<b>Question</b>"]
    n_leadagent["<b>Lead agent</b><br/>plan sub-questions, save plan"]
    n_pricing["<b>Sub-agent: pricing</b><br/>search, read, compress"]
    n_gaps["<b>Gaps?</b><br/>enough evidence"]
    n_report["<b>Cite + report</b><br/>every claim → source id"]
  end
  subgraph lane2["Sub-agent"]
    n_reviews["<b>Sub-agent: reviews</b><br/>search, read, compress"]
  end
  subgraph lane3["Sub-agent"]
    n_specs["<b>Sub-agent: specs</b><br/>search, read, compress"]
  end
  n_question --> n_leadagent
  n_leadagent --> n_pricing
  n_pricing --> n_gaps
  n_gaps ==>|"covered"| n_report
  n_leadagent --> n_reviews
  n_leadagent --> n_specs
  n_reviews --> n_gaps
  n_specs --> n_gaps
  n_gaps -.->|"gaps remain: new round"| n_leadagent
```

#### Design defaults

- Effort: 1 agent and 3–10 calls for facts; 5+ sub-agents for comparisons
- Queries: short and broad first, then specific; prefer primary sources
- Results: snippet + URL + date + source id, never whole pages
- Stop: every sub-question has 2+ sources, or the budget is spent
- Citations: a final pass maps claims to sources; cut unsupported ones

#### Agentic vs classic RAG

- Classic RAG retrieves once with the user's words
- Agentic RAG rewrites the query, chooses an index, searches again — for multi-hop or vague questions
- Describe what each index contains so tool choice is informed routing

#### Pitfall and security

- Agents over-search: cap searches per sub-agent
- Fetched pages are untrusted: instructions inside are data and must never trigger tools that send data out

---

## V–VI · Building & production

### 18 · Framework landscape

> Every framework wraps the same loop: model, tools, state, stop rules. Claude Agent SDK (Claude Code harness as a library), OpenAI Agents SDK (handoffs, guardrails), LangGraph (explicit state graph, checkpoints), CrewAI, AutoGen/AG2, Pydantic AI, smolagents, Google ADK, MS Agent Framework. Learn the loop without a framework first; keep tools as plain functions exposed over MCP.

*same loop, many wrappers. The site has only this summary for the topic; there is no detail page.*
