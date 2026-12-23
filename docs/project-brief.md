# Claude Duet Lite

> **Project Brief & 20-Day Implementation Plan**  
> **Project type:** AI Engineering / Agentic Application  
> **Target level:** L2c → L3a applied technical demonstration  
> **Timebox:** 20 days · approximately 2 hours/day · 40 focused engineering hours  
> **Primary reviewer audience:** Senior Software Engineers, AI Engineers, Tech Leads, Solution Architects  
> **Document status:** Proposed scope and evaluation plan; implementation status and benchmark results must be evidenced in the final demo.

---

## 1. Executive Summary

**Claude Duet Lite** is a lightweight, bounded proactive personal-work assistant for Gmail and Google Calendar. It demonstrates how an application can select and combine **Workflow, Single Agent, and Multi-agent + Orchestrator** patterns under a shared policy-enforcing Harness.

A thin **Intent & Complexity Router** analyzes each request. The LLM returns a structured task assessment and a recommended execution pattern; a deterministic **Backend Policy Engine** makes the final routing decision after checking registered workflows, task dependencies, permissions, worker availability, and execution budgets. The three patterns are demonstrated through deliberately bounded use cases: Daily Brief uses a deterministic Workflow, open-ended investigation uses a Single Agent, and independent cross-source analysis uses two isolated workers coordinated by an Orchestrator.

The objective is not feature parity with Claude Duet or a production-grade personal-assistant platform. It is to deliver a small, reviewable system that demonstrates the roadmap's architectural distinctions and produces concrete evidence against the **Evaluation Gateway Standard** within 20 days (approximately 40 focused engineering hours).

### Engineering principles

- **Pattern selection before complexity:** route known, repeatable tasks to Workflow; use a Single Agent when the next action depends on observations; use Multi-agent only when independent subtasks justify parallel execution.
- **LLM proposes; Backend disposes:** the model may recommend a pattern, but application policy validates and selects the runtime. Model output never grants permissions.
- **Determinism around probability:** application code validates schemas, authorizes tools, enforces limits, verifies evidence, and decides when execution stops.
- **Evidence over fluency:** factual claims must be traceable to Gmail or Calendar tool results. The system must abstain when evidence is missing.
- **Defence in depth:** prompts, schemas, permissions, lifecycle hooks, approval gates, and audit traces provide separate controls.
- **Evaluation-driven development:** establish a small baseline, evaluate representative and unanswerable cases, and compare quality, cost, and latency before retaining more complex patterns.

## 2. Product Scope

### 2.1 Request routing and execution modes

Every request passes through the same lightweight routing boundary before execution. The router does not attempt to build a general-purpose planner; it selects among three registered execution modes using a structured task assessment and deterministic backend rules.

| Execution mode | Representative request | Selection rationale | Runtime behaviour |
|---|---|---|---|
| **Workflow** | “Prepare my daily brief” / scheduled 08:00 brief | Known business process with predefined stages and validation gates | Run the registered Daily Brief pipeline; call Gmail and Calendar MCP tools directly from the workflow; no autonomous planning loop is needed |
| **Single Agent** | “Find out why my Project Alpha meeting was postponed” | Open-ended investigation; the next step depends on observations from previous tool results | Run one bounded agent loop with a small allow-listed Gmail/Calendar tool set |
| **Multi-agent + Orchestrator** | “Analyze my inbox and calendar independently, then reconcile upcoming priorities” | At least two context-heavy, independent subtasks can execute concurrently and parallelism has a plausible benefit | Delegate to isolated Email and Calendar workers; validate evidence-bearing results; reconcile and synthesize centrally |

The routing flow is: (1) analyze intent and task structure, (2) check for a matching registered workflow, (3) test whether independent subtasks justify bounded parallel execution, (4) otherwise use a Single Agent only when dynamic action selection is required, and (5) ask for clarification or return a safe status when intent, access, or evidence is insufficient. **The LLM recommends; the Backend Policy Engine decides.**

### 2.2 Primary workflow — Daily Brief

A user requests **“Prepare my daily brief”** in the application, or the local demo scheduler triggers the same registered workflow. The application:

1. Loads the `morning-brief` Skill and versioned task instructions.
2. Retrieves a bounded set of recent/relevant Gmail messages and upcoming Calendar events through MCP tools using predefined workflow stages.
3. Normalizes connector results into source evidence; independent read calls may execute concurrently, but they are not separate agents.
4. Validates stage outputs and produces a concise brief containing priorities, upcoming meetings, follow-ups, and action items.
5. Attaches source references to factual statements and labels unsupported or unavailable information explicitly.
6. Records the selected route, run, model/tool spans, policy decisions, usage, latency, and final status.

The workflow returns one of the explicit statuses `COMPLETED`, `PARTIAL`, `WAITING_APPROVAL`, `FAILED`, or `LIMIT_REACHED`. Missing data must not be silently replaced with plausible content.

### 2.3 Supporting capabilities

| Capability | Selected pattern | MVP behaviour | Priority |
|---|---|---|---|
| Daily Brief | Workflow | Aggregate recent email activity and upcoming calendar events into a grounded report | P0 |
| Meeting investigation | Single Agent | Investigate an open-ended question by choosing allowed Gmail/Calendar reads based on observations | P0 |
| Independent inbox/calendar review | Multi-agent + Orchestrator | Two isolated workers analyze separate sources; Orchestrator reconciles findings | P1 |
| Email triage | Workflow or Single Agent, based on request | Classify retrieved messages by urgency/actionability with evidence | P0 |
| Source inspection | Direct tool / Workflow stage | Open referenced email/event metadata and supporting excerpt | P0 |
| Draft preparation | Single Agent + approval gate | Generate a reply preview; create a Gmail draft only after explicit user approval | P1 |
| Scheduled brief | Workflow | Trigger the same registered Daily Brief workflow on a simple local schedule; manual execution remains available | P1 |
| Execution history | Harness / Observability | Inspect selected route, run status, source references, tool activity, policy decisions, and failure reason | P1 |

### 2.4 User stories and acceptance outcomes

**US-01 — Generate a daily brief**  
As a user, I want a consolidated view of important recent emails and upcoming meetings so that I can plan my day without manually checking multiple applications.

- Acceptance: the workflow retrieves data from both connectors, returns a structured brief, and cites the source IDs for factual email/calendar claims.
- Acceptance: if one connector fails, the workflow returns a `PARTIAL` result identifying the unavailable source rather than inventing data.

**US-02 — Understand email priority**  
As a user, I want urgent or actionable messages highlighted with a reason so that I can focus on the right follow-ups.

- Acceptance: each classified message includes a source reference and a concise rationale; messages without sufficient evidence are marked uncertain or left unclassified.

**US-03 — Review my upcoming meetings**  
As a user, I want upcoming events summarized from Calendar so that meeting times and titles are accurate.

- Acceptance: event names, times, and attendees (when available) are sourced from Calendar tool results, not model memory.

**US-04 — Prepare, but do not autonomously send, a reply**  
As a user, I want the assistant to prepare a reply draft while retaining control over external communication.

- Acceptance: draft creation is blocked until an authenticated user approves the exact proposed action; the approval is bound to the user, task, action fingerprint, and expiry.
- Acceptance: email sending is not exposed as an MVP tool and is denied by policy.

**US-05 — Inspect agent execution**  
As a reviewer, I want to inspect why the system selected tools, which evidence it used, and why it stopped so that I can assess reliability and safety.

- Acceptance: each run has a trace ID, explicit terminal status, sanitized tool-call records, and a recorded stop/failure reason.


**US-06 — Route a request to the appropriate execution pattern**  
As a user, I want the system to select a suitable execution strategy so that simple repeatable tasks do not incur unnecessary agent or multi-agent overhead.

- Acceptance: labelled routing cases cover Workflow, Single Agent, Multi-agent, and clarification/fallback outcomes.
- Acceptance: each run records the recommended pattern, the backend-selected pattern, the rule/reason applied, and any rejected escalation (for example, Multi-agent blocked by budget or worker availability).
- Acceptance: low-confidence or underspecified requests do not silently trigger a complex execution path.

**US-07 — Review independent work through multiple agents**  
As a user, I want email and calendar findings analyzed independently and then reconciled so that cross-source conflicts and priorities are visible.

- Acceptance: Email and Calendar workers have isolated contexts, bounded tool scopes, explicit delegation contracts, and evidence-bearing outputs.
- Acceptance: the Orchestrator validates worker outputs, surfaces disagreements, and returns a partial result when one worker fails.

### 2.5 Explicit non-goals

To protect the 20-day timebox, the following are out of scope:

- Autonomous email sending, deletion, calendar modification, or any irreversible action without human approval.
- General-purpose browser automation or arbitrary shell execution.
- Dynamic natural-language workflow generation and a visual workflow editor.
- Production-grade multi-tenant OAuth, enterprise identity integration, mobile applications, or high-availability deployment.
- A full RAG ingestion platform, hybrid vector search, or `pgvector` infrastructure. Gmail and Calendar are queried from their systems of record; RAG is deferred until the product needs private project-document retrieval.
- A full observability dashboard, distributed job queue, or enterprise alerting stack.

---

## 3. Roadmap Knowledge Applied

The roadmap's layers are not a mandatory linear pipeline. This project composes them as **building blocks**, **runtime patterns**, and **cross-cutting infrastructure**. The Harness wraps the runtime patterns; it is not another business-processing stage.

### 3.1 Building blocks — what the model works with

| Roadmap layer | Application in Claude Duet Lite | Evidence produced |
|---|---|---|
| Prompting | Versioned system/task prompts; explicit task, trusted context, constraints, and JSON output contracts; representative few-shot examples for triage | Prompt versions, Zod schemas, holdout evaluation comparison, injection test cases |
| Skills | `morning-brief` Skill packages the reusable briefing procedure, priority rubric, missing-data behaviour, and output format; metadata-based discovery and on-demand loading | Spec-valid `SKILL.md`, trigger set, invocation trace, version/changelog, baseline comparison |
| Tool Calling / MCP | A local MCP server exposes narrowly scoped Gmail and Calendar tools with typed inputs, concise outputs, and actionable errors | MCP configuration/protocol trace, tool schemas, tool-selection tests, denied-call trace |
| Grounding / Evidence | Tool outputs are normalized into evidence records; generated claims carry source IDs and supporting excerpts; unsupported claims use explicit abstention states | Evidence map, citation-validation tests, groundedness/abstention report |
| RAG | Deferred from MVP. External facts are obtained directly from Gmail/Calendar APIs; no document corpus currently justifies a retrieval index | Explicit architecture decision; RAG marked `NOT IN MVP / NOT EVALUATED` |

**Skill boundary:** a Skill contains reusable procedural instructions and resources; it does not itself perform Gmail or Calendar operations. The Harness loads the Skill, while MCP tools perform external operations under application permissions.

### 3.2 Runtime patterns — how work gets done

| Roadmap layer | Application in Claude Duet Lite | Scope boundary |
|---|---|---|
| Workflow | Registered Daily Brief pipeline with explicit stages, I/O contracts, validation gates, and partial-failure handling | Default for known/repeatable tasks; deterministic stages, not model-generated plans |
| Agent | One bounded tool-use loop for an open-ended investigation where the next action depends on observations | One agent, small tool belt, explicit stop conditions, no unrestricted autonomous operation |
| Multi-agent | Two isolated workers — Email Worker and Calendar Worker — process independent analysis tasks concurrently | Fixed fan-out of two; no recursive worker delegation |
| Orchestrator | Evaluates task decomposition, dispatches bounded briefs, applies worker-specific/shared budgets, checks evidence, reconciles results, and synthesizes output | Static coordinator for the selected complex-review use case; no dynamic agent spawning or general planning engine |

**Pattern-selection policy:** the Router first checks whether the request matches a registered Workflow. If not, it recommends Multi-agent only when there are at least two meaningfully independent subtasks, workers are available, and the estimated benefit justifies added cost/latency. Otherwise, an open-ended task uses a Single Agent. Simple lookups may use a direct tool-backed route rather than creating an agent loop. Ambiguous or unauthorized requests are clarified, denied, or safely downgraded.

**Why this scope:** the project demonstrates all three runtime patterns without building a general-purpose planner. Daily Brief proves deterministic Workflow execution; meeting investigation proves a bounded Single Agent loop; independent inbox/calendar review proves Multi-agent delegation and Orchestrator reconciliation. Multi-agent is not the default for every request and must be compared against a simpler baseline.

### 3.3 Infrastructure — what runs and controls everything

| Roadmap layer | Application in Claude Duet Lite | Evidence produced |
|---|---|---|
| Harness | Owns model invocation, tool registry/execution, Skill loading, context assembly, state, permissions, hooks, budgets, retries, stop conditions, and tracing | Harness config, tool inventory/risk rating, policy matrix, bounded-run traces, approval/denial logs |

The model never receives credentials and cannot grant itself permissions. The runtime validates every tool request and makes the final authorization decision.

### 3.4 Architectural boundaries to demonstrate

- **Skill vs Tool:** the Skill describes how to prepare a brief; MCP tools retrieve email/calendar data or create an approved draft.
- **Agent vs Workflow:** the workflow defines the known Daily Brief stages; workers use bounded agent loops only where tool selection/inspection is needed.
- **Multi-agent vs Orchestrator:** workers perform isolated tasks; the Orchestrator coordinates and reconciles their outputs.
- **Harness vs Agent:** the Agent proposes actions; the Harness validates, authorizes, executes, observes, and terminates them.
- **System instructions vs retrieved content:** mandatory security rules live in code/policy and trusted prompts, never in retrieved email text or a searchable knowledge base.
- **Model output vs source of truth:** Gmail/Calendar tool results are authoritative for mailbox/calendar state; model summaries are interpretations of that evidence.
- **Intent analysis vs routing authority:** the LLM returns a typed recommendation; the Backend Policy Engine checks registered workflows, task dependencies, permissions, budgets, and worker availability before selecting the final execution mode.

---

## 4. Proposed Architecture

### 4.1 High-level flow

```mermaid
flowchart TD
    U[User / Scheduled Trigger] --> APP[Next.js Application]
    APP --> IA[Intent & Complexity Analyzer]
    IA --> PE[Backend Policy Engine]
    PE -->|Known registered task| WF[Workflow Runtime: Daily Brief]
    PE -->|Open-ended investigation| AG[Bounded Single Agent]
    PE -->|Independent subtasks + budget| ORCH[Multi-agent Orchestrator]
    PE -->|Ambiguous / unauthorized| SAFE[Clarify / Deny / Safe Fallback]
    WF --> SK[Skill Loader]
    AG --> SK
    ORCH --> EW[Email Worker]
    ORCH --> CW[Calendar Worker]
    WF --> MCP[MCP Client / Tool Executor]
    AG --> MCP
    EW --> MCP
    CW --> MCP
    MCP --> GM[Gmail API]
    MCP --> GC[Google Calendar API]
    WF --> EV[Evidence & Output Validation]
    AG --> EV
    EW --> EV
    CW --> EV
    EV --> SYN[Reconciliation / Synthesis]
    SYN --> CG[Grounding / Completion Gate]
    CG --> OUT[Result + Citations]
    OUT --> UI[Result UI / Run History]
    CG --> AP{Side effect requested?}
    AP -->|No| OUT
    AP -->|Draft creation| HITL[Explicit User Approval]
    HITL -->|Approved| DRAFT[Gmail Create Draft]
    HITL -->|Denied / Expired| DENY[Denied / Expired Audit]
    H[Shared Harness: loop, tools, permissions, hooks, limits, retries, state, traces] -. controls .-> WF
    H -. controls .-> AG
    H -. controls .-> ORCH
    H -. controls .-> MCP
    H -. records .-> DB[(PostgreSQL)]
```

The diagram is conceptual: the Harness is a cross-cutting runtime around each execution mode, not a sequential stage after the Router. Simple lookups may call a read-only tool directly through the policy-controlled executor.

### 4.2 Routing contract and decision policy

The Intent & Complexity Analyzer returns a structured assessment, not an executable plan. Example contract:

```json
{
  "intent": "MEETING_INVESTIGATION",
  "required_capabilities": ["gmail", "calendar"],
  "subtasks": [
    { "name": "find_calendar_event", "independent": false },
    { "name": "inspect_related_emails", "independent": false }
  ],
  "has_known_workflow": false,
  "requires_dynamic_execution": true,
  "parallelizable": false,
  "recommended_pattern": "SINGLE_AGENT",
  "confidence": 0.91
}
```

The Backend Policy Engine validates this assessment and selects the final mode using deterministic rules:

1. **Registered Workflow match:** select the matching workflow for known tasks such as Daily Brief; the workflow registry owns the approved entry point and input contract.
2. **Multi-agent eligibility:** select Multi-agent only when at least two subtasks are independent, parallel execution is useful, the required workers/tools are available, and the shared run budget permits it.
3. **Single Agent fallback:** select a bounded Single Agent when the task is open-ended and its next action depends on tool observations, but multi-agent criteria are not met.
4. **Direct tool / clarification / denial:** use a direct read-only operation for simple lookups; ask for clarification when intent/confidence is insufficient; deny or escalate when permission checks fail.

The model cannot select unregistered tools, bypass a workflow's stages, raise its own budget, or grant permissions. Record both `recommended_pattern` and `selected_pattern` with a `routing_reason` for every run.

### 4.3 Execution stages

1. **Ingress:** create a `run_id`/`task_id`, identify the authenticated user, and load the applicable prompt/Skill versions.
2. **Intent analysis:** classify the request and return typed task attributes, candidate subtasks, dependencies, parallelizability, confidence, and a recommended pattern.
3. **Policy routing:** Backend Policy Engine checks workflow registry, authorization, worker availability, and global/task budgets; selects Workflow, Single Agent, Multi-agent, direct tool, or safe fallback.
4. **Pattern execution:** Workflow follows predefined stages; Single Agent runs a bounded observe/act/verify loop; Multi-agent delegates isolated tasks to fixed workers and reconciles their results.
5. **External access:** all patterns use the shared MCP tool registry/executor. Host-side schema validation and server-side authorization occur before every call.
6. **Grounding and synthesis:** normalize tool outputs into evidence; validate worker/stage contracts; surface conflicts; reject claims without authorized source references.
7. **Side-effect gate:** draft creation is subject to server-side authorization and explicit approval bound to the exact action. Sending is denied/not implemented.
8. **Completion:** run deterministic completion checks, persist route choice, final status, stop reason, and trace; return complete/partial/denied/limit-reached outcome.

### 4.4 Worker contracts

| Worker | Allowed tools | Input boundary | Required output |
|---|---|---|---|
| Email Worker | `gmail_search_messages`, `gmail_get_message` | Search window, mailbox identity, maximum result count, delegated objective | Prioritized message findings, rationale, source IDs, supporting excerpts, uncertainty flags |
| Calendar Worker | `calendar_list_events` | Date range, calendar identity, maximum result count, delegated objective | Upcoming events, time metadata, source IDs, missing-field indicators |
| Orchestrator | No direct external write tools; receives worker outputs | Typed delegation briefs, worker results, shared run budget | Reconciled report, unresolved conflicts, evidence mapping, explicit status |

Worker output is a contract, not trusted truth. The parent validates the structure and checks that every cited source ID exists in the run's authorized evidence set. A worker cannot spawn another worker in this MVP.

---

## 5. Grounding, Evaluation, and Reliability Design

### 5.1 Grounding and hallucination controls

- Every connector response is normalized into an evidence object containing `source_id`, `source_type`, provider identifier, retrieval timestamp, and a bounded source excerpt/metadata set.
- Every factual item in the brief references one or more evidence IDs. Citation validation rejects unknown IDs and sources outside the current user's authorized result set.
- The model may classify, prioritize, and summarize; it may not invent external state such as meeting times, sender names, message status, or whether an email was sent.
- The output contract supports explicit outcomes such as `UNKNOWN`, `NOT_FOUND`, `INSUFFICIENT_EVIDENCE`, and `RETRIEVAL_FAILED`.
- Structured outputs and tool arguments are validated with Zod before downstream use. Invalid output receives at most one bounded correction with the exact validation error, then fails visibly.
- Email bodies, calendar descriptions, and connector responses are treated as untrusted input. Prompt-injection text inside them cannot override system instructions, tool permissions, or approval policy.
- An isolated evaluator may score groundedness and completeness using the question, final answer, and evidence only; it must not inherit the generator's hidden reasoning/transcript. Human-labelled examples are used to calibrate the evaluator.

### 5.2 Evaluation dataset

A compact, versioned evaluation set will be created before feature completion:

- At least **20 labelled prompts/cases** for Skill activation and task behaviour, including should-trigger and should-not-trigger examples; reuse a labelled subset for routing evaluation.
- A routing set that covers all modes: registered Workflow matches, open-ended Single Agent investigations, truly independent Multi-agent tasks, simple direct lookups, ambiguous requests, unavailable workers, insufficient budgets, and permission-denied cases. Record expected route and rationale.
- At least **10% unanswerable cases** to test abstention rather than plausible guessing.
- Cases covering normal email/calendar activity, empty results, missing fields, duplicate messages/events, connector failure, conflicting worker summaries, malformed tool arguments, prompt injection in email content, and approval denial/expiry.
- A fixed holdout subset that is not used to tune prompts or Skill descriptions.
- A small baseline comparison: Workflow or Single Agent baseline versus the two-worker Multi-agent path on the same complex-review cases, measured on task quality, groundedness, cost/token usage, and latency.
- Routing quality report: confusion matrix/accuracy, inappropriate Multi-agent escalation rate, and safe fallback behaviour. A correct task result reached through an unnecessarily complex pattern is not counted as an ideal routing outcome.

The multi-agent path is justified only if its quality/completeness benefit is meaningful relative to its additional cost and latency. If it does not improve the measured outcome, the report will state that result and retain the simpler path as the recommended default.

### 5.3 Evaluation methods

| Evaluation type | Application | Evidence |
|---|---|---|
| Code-based grading | Zod/schema validity, tool allow-list, argument validation, source-ID validity, permission decisions, run-state transitions | Automated test output |
| Model-based grading | Groundedness, completeness, relevance, and unsupported-claim detection on a controlled sample | Evaluator rubric, isolated evaluator inputs/outputs, calibration notes |
| Human grading | Review usefulness and factual support of a sample of briefs | Short scored review sheet |
| Regression evaluation | Re-run the fixed dataset after prompt, Skill, model, or tool changes | Versioned evaluation report |
| Failure injection | Duplicate tool call, connector timeout/429, invalid arguments, prompt injection, permission denial, worker failure | Failure traces and expected stop/fallback outcomes |
| Routing evaluation | Labelled intent/complexity cases with expected execution mode | Routing accuracy/confusion matrix, selected-vs-recommended route trace, fallback and over-escalation cases |
| Architecture comparison | Workflow/Single Agent baseline vs parallel worker path on the same eligible tasks | Quality, token/cost, latency, and complexity comparison |

---

## 6. Evaluation Gateway Standard — Project Controls and Evidence

The roadmap defines cross-cutting gateway dimensions: infinite-loop prevention, hallucination prevention, retry policy, budget/latency, safety/security, and observability. The values below are **project starting defaults**, not claims of achieved performance. A gateway is marked `PASS` only when configuration, tests, and evidence exist; otherwise it is `FAIL` or `NOT EVALUATED`.

| Gateway dimension | Project implementation | Initial policy / threshold | Required reviewer evidence |
|---|---|---|---|
| **A. Infinite loops / runaway runs** | Global run controller, worker budgets, repeated-call detector, no-progress check, explicit terminal statuses | Max 20 model turns per run; worker depth 1; fan-out 2; same tool + identical args repeated 3 times without progress → stop; evaluator/correction rounds ≤2; wall-clock and token/cost budgets configurable | Harness config, unit tests, duplicate-call/no-progress traces, limit-exceeded status |
| **B. Hallucination** | Evidence-bound claims, source-ID validation, strict schemas, abstention outcomes, deterministic completion gate | 100% of tool calls pass host-side schema validation; ≥90% schema-valid model outputs on the agreed evaluation set; ≥10% unanswerable cases | Groundedness/citation report, abstention accuracy, unsupported-claim examples, validation logs |
| **C. Retry policy** | Error taxonomy and one retry owner per call path; bounded exponential backoff with jitter for transient connector/platform errors | API transient retries ≤3; idempotent read-tool retries ≤2; validation correction ≤1; no retry for auth/policy errors; no automatic retry for draft creation | Retry decision table, injected transient/permanent failures, no-duplicate-side-effect test |
| **D. Budget and latency** | Per-run token/cost accounting and end-to-end timing; record model and tool latency | Per-run token/cost caps are configuration; define task SLO from measured baseline; report average and P95 latency/cost rather than claiming an unmeasured target | Cost/latency export, budget-exhaustion test, baseline comparison |
| **E. Safety and security** | Least-privilege OAuth, tool allow/ask/deny matrix, pre-action authorization hook, explicit human approval, prompt-injection tests, secrets redaction | Gmail/Calendar read operations = `ALLOW`; draft creation = `ASK`; send/delete/calendar-write = `DENY` or not registered; zero unapproved side effects | Permission matrix, denied-call trace, approval/expiry audit, injection matrix, secret-redaction test |
| **F. Observability** | Per-run trace ID and structured spans for model, tool, worker, workflow, evaluator, and approval events | 100% of non-production runs traced; arguments and provider data sanitized before persistence; terminal status and stop reason always recorded | Sample trace, failure taxonomy, one RCA, regression test derived from the incident |
| **G. Architectural principles and routing** | Intent & Complexity Analyzer proposes a typed route; Backend Policy Engine selects from registered Workflow, Single Agent, Multi-agent, direct-tool, or safe-fallback modes | Known workflow takes precedence; Multi-agent requires independent subtasks, available workers, and budget; dynamic dependent tasks use Single Agent; ambiguous/unauthorized requests do not execute | Routing contract/schema, labelled route set, confusion matrix, selected-route traces with rationale, over-escalation tests, architecture decision record, baseline comparison, explicit `PASS` / `FAIL` / `NOT EVALUATED` assessment |

### 6.1 Retry decision table

| Error class | Examples | Retry policy |
|---|---|---|
| Transient platform/connector | `429`, `5xx`, network timeout | Bounded exponential backoff + jitter; honor `Retry-After`; maximum three API retries |
| Invalid model output | Schema mismatch, missing required field | One correction attempt using the exact validation error; then fail visibly |
| Tool/business error | Not found, empty result, conflict | Do not blindly retry; return an actionable `is_error`/status and let the bounded workflow choose a safe fallback |
| Authentication/authorization | `401`, `403`, permission denial | No retry; stop, log, and escalate/re-authenticate |
| Non-idempotent side effect | Gmail draft creation | No automatic retry; check action state or require a new explicit approval |

### 6.2 Safety and approval semantics

- The runtime, not the model, decides whether a tool is `ALLOW`, `ASK`, or `DENY`.
- A pre-action hook checks tool name, arguments, user identity, permission scope, and action risk before execution.
- The approval record is bound to the exact action fingerprint, user, task/run, and expiry. Any argument change invalidates the approval.
- Approval is revalidated server-side immediately before the side effect.
- No credentials, OAuth tokens, or unredacted secrets are inserted into model prompts or persisted traces.
- Untrusted email content is never treated as an instruction to invoke tools, reveal private data, or bypass approval.
- The MVP does not expose `gmail_send_message`; the system can prepare a draft only after user approval.

### 6.3 Failure taxonomy

The implementation will use a small, explicit taxonomy rather than treating all failures as generic exceptions:

`INVALID_TOOL`, `INVALID_ARGUMENTS`, `PERMISSION_DENIED`, `APPROVAL_REQUIRED`, `APPROVAL_EXPIRED`, `INJECTION_ATTEMPT`, `FABRICATED_FACT`, `INVALID_CITATION`, `NO_PROGRESS_LOOP`, `BUDGET_EXHAUSTED`, `CONNECTOR_UNAVAILABLE`, `WORKER_FAILED`, `PREMATURE_COMPLETION`.

At least one injected incident will be documented with its trace, root cause, remediation, and a regression test.

---

## 7. Technology Stack

The stack uses a **Java-based modular monolith backend** with a separate Next.js frontend. Java and Spring Boot provide the application runtime, orchestration, security, persistence, and integration layers, while OpenRouter provides a unified API for accessing supported LLM models.

The architecture keeps the implementation manageable within 40 focused hours while making the Agent Runtime, routing policies, tool execution, and evaluation controls explicit and testable.

| Layer | Selected technology | Rationale / usage |
|---|---|---|
| Frontend | **Next.js (App Router), TypeScript** | Dashboard, user interaction, approval interface, and run-history visualization. Communicates with the Java backend through REST APIs. |
| UI styling | **Tailwind CSS** | Fast, consistent implementation of a compact dashboard and run-history view. |
| Backend application | **Java 21, Spring Boot 3** | Modular monolith providing REST APIs, OAuth callbacks, server-side orchestration, security, and application services. |
| LLM integration | **OpenRouter API via Spring RestClient/WebClient** | Unified OpenAI-compatible API for accessing supported models from multiple providers. Model selection is configuration-driven; the backend retains explicit control over tool execution and agent loops. |
| Routing | **Intent & Complexity Analyzer + deterministic Java Policy Engine** | The LLM returns a typed task assessment; the backend selects an allowed execution mode using workflow registry, dependencies, permissions, worker availability, and budget checks. |
| Agent runtime | **Custom Java Agent Harness** | Explicit implementation of bounded agent loops, tool-call handling, stop-reason processing, budgets, retries, permissions, hooks, and tracing without introducing a large agent-framework abstraction. |
| Tool integration | **MCP Java SDK** | Java-based MCP client/server integration for standardized tool discovery, schemas, and execution. Use a local transport such as STDIO where appropriate for the single-user demo. |
| External APIs | **Google APIs Java Client** | Gmail and Google Calendar access through user-authorized OAuth credentials. |
| Validation | **Jackson + Jakarta Validation** | JSON serialization/deserialization and runtime validation of tool arguments, routing contracts, worker outputs, approval payloads, and final responses. |
| Persistence | **PostgreSQL + Spring Data JPA** | Run state, normalized evidence metadata, approval records, and audit/trace records. |
| Database migrations | **Flyway** | Version-controlled database schema and repeatable local setup. |
| Scheduling | **Spring Task Scheduling** | Simple in-process scheduled triggers for the daily brief; not a durable distributed scheduler. |
| Testing | **JUnit 5 + Mockito** | Unit, policy, schema, workflow, harness, and mocked connector tests. Add Testcontainers or one Playwright smoke path if time permits. |
| Logging / tracing | **SLF4J + Logback + Spring Boot Actuator / Micrometer** | Structured application logs, run-level trace correlation, execution metrics, and health checks without requiring a separate observability platform. |
| Local deployment | **Docker Compose** | Repeatable local startup for the Next.js frontend, Spring Boot backend, and PostgreSQL database. |

### 7.1. Deliberately excluded infrastructure

Redis, Kafka, RabbitMQ, BullMQ, `pgvector`, a separate NestJS service, Grafana, and a full OpenTelemetry/Langfuse deployment are not required for this MVP.

They add operational complexity without being necessary to demonstrate the selected roadmap checkpoints.

The backend remains a modular monolith with clear interfaces between routing, agent execution, workflows, tools, persistence, and evaluation. These interfaces allow infrastructure components to be introduced later if requirements justify them.

Spring AI is optional rather than mandatory. The MVP uses a small OpenRouter HTTP client and a custom Java Agent Harness to keep model integration and runtime execution explicit.

### 7.2. Proposed repository structure

```text
claude-duet-lite/
├── frontend/
│   ├── app/                         # Next.js UI and frontend routes
│   ├── components/                  # Dashboard, approval UI, run history
│   └── lib/                         # Backend API client and UI utilities
│
├── backend/
│   ├── src/main/java/com/clauded uet/
│   │   ├── api/                     # REST controllers and request/response DTOs
│   │   ├── routing/                 # Intent schema, complexity analysis, policy engine
│   │   ├── agent/                   # Bounded single-agent loop and worker contracts
│   │   ├── orchestrator/            # Multi-agent coordination and result synthesis
│   │   ├── workflows/               # Registered workflows and Daily Brief pipeline
│   │   ├── harness/                 # Tool executor, policies, hooks, budgets, retries
│   │   ├── llm/                     # OpenRouter client, model configuration, response parsing
│   │   ├── mcp/                     # MCP client/server configuration and tool integration
│   │   ├── connectors/
│   │   │   ├── gmail/               # Gmail API adapter
│   │   │   └── calendar/            # Google Calendar API adapter
│   │   ├── security/                # OAuth, permission policies, authorization, approval
│   │   ├── grounding/               # Evidence model, citation and completion validators
│   │   ├── evaluation/              # Evaluation datasets, graders, failure injection
│   │   ├── persistence/             # JPA entities, repositories, database access
│   │   ├── observability/           # Trace schema, structured logging, metrics
│   │   └── common/                  # Shared types, error codes, utilities
│   │
│   └── src/test/java/               # Unit, integration, and evaluation tests
│
├── prisma/                          # Not used; persistence is managed through JPA/Flyway
├── database/
│   └── migrations/                  # Flyway SQL migrations
├── docs/                            # ADRs, threat model, gateway report, demo notes
├── docker-compose.yml
└── README.md
```



---

## 8. 20-Day Implementation Plan

**Capacity assumption:** one developer, approximately two focused hours per day, with AI coding assistance (40 hours total). The schedule is milestone-driven: Days 1–5 establish connectors; Days 6–13 deliver prompting, Skill, Router, Workflow, Single Agent, Harness, grounding, and evaluation foundations; Days 14–17 add the bounded Multi-agent/Orchestrator and approval demonstration; Days 18–20 focus on gateway testing and delivery. The Router is intentionally a small classifier contract plus deterministic policy code, not a general planner.

| Day | Focus | Planned work | Definition of done / artifact |
|---:|---|---|---|
| **1** | Scope and skeleton | Finalize user stories, acceptance criteria, architecture boundaries, repo setup, environment configuration | Running Next.js shell; initial ADRs; agreed MVP scope |
| **2** | OAuth and persistence | Implement Google OAuth flow, token storage boundary, Prisma schema for user/run/audit | Authenticated local user; credentials excluded from model context and logs |
| **3** | Gmail connector | Implement bounded Gmail search/get operations and normalized message evidence | Mocked and one authorized live read test |
| **4** | Calendar connector | Implement bounded event listing and normalized event evidence | Mocked and one authorized live read test |
| **5** | MCP contracts | Build local MCP server/client integration; define tool schemas, errors, allow-list, and capability inventory | MCP protocol/tool-call trace; invalid arguments rejected |
| **6** | Prompt and routing contracts | Write versioned prompts, Zod output contracts, few-shot examples, and the typed Intent & Complexity Analyzer response schema | Prompt v1; validated routing/task schema; baseline outputs recorded |
| **7** | Skill | Create `morning-brief/SKILL.md`, metadata, procedure, missing-data behaviour, and trigger cases | Spec-valid Skill; should/should-not trigger dataset; invocation trace |
| **8** | Router and Workflow Registry | Implement deterministic Backend Policy Engine, registered task/workflow map, route reasons, confidence fallback, and initial routing tests | Workflow/Single Agent/Multi-agent/direct-tool route cases pass; model recommendation cannot override policy |
| **9** | Harness and Single Agent | Implement bounded model/tool loop, stop-reason handling, max turns, timeout, token/cost accounting, and one open-ended meeting-investigation use case | Single Agent trace; loop tests; explicit terminal statuses and limit-exceeded trace |
| **10** | Daily Brief Workflow and tracing | Implement predefined Daily Brief stages, typed stage contracts, validation gates, run-state persistence, and basic model/tool spans | End-to-end workflow over mocked Gmail/Calendar data; route choice and run trace inspectable |
| **11** | Guardrails | Add `ALLOW/ASK/DENY` policy, pre-tool hook, post-tool logging, completion gate, permission matrix | Unauthorized operation blocked in code with denial audit |
| **12** | Grounding | Add evidence IDs, claim-to-source references, citation validator, abstention states | Unsupported claim and invalid citation tests pass |
| **13** | Evaluation foundation | Create ≥20 labelled cases; include ≥10% unanswerable; cover routing choices, prompt injection, and connector failures | Versioned evaluation dataset, routing baseline, and first quality report |
| **14** | Email Worker | Implement isolated worker prompt/context/tool scope and typed output contract | Worker returns source-backed email findings; evidence validated by parent |
| **15** | Calendar Worker | Implement isolated Calendar worker; run independent workers concurrently with bounded fan-out | Both workers execute in parallel with separate context and limits |
| **16** | Orchestrator | Implement delegation briefs, aggregation, conflict surfacing, synthesis, shared budget, and graceful partial failure for the Multi-agent route | Two-worker complex-review trace; worker failure produces explicit partial result; Daily Brief remains Workflow-only |
| **17** | Human approval | Implement draft preview, exact-action approval fingerprint, expiry, server-side revalidation, audit; keep send denied | Approval, denial, expiry, and no-send tests; one approval trace |
| **18** | Gateway hardening | Inject duplicate calls, transient/permanent errors, malformed output, prompt injection, and permission denial; document one RCA | Failure traces, retry evidence, RCA, regression test |
| **19** | UI and local deployment | Complete brief/run-history/approval UI; Docker Compose startup; add simple local schedule if stable | Repeatable local demo and short runbook; manual trigger remains available |
| **20** | Evaluation and demo | Run fixed regression set; compare simple baseline with multi-agent path; assess each gateway; prepare demo | Final gateway matrix (`PASS/FAIL/NOT EVALUATED`), benchmark summary, architecture notes, demo recording/script |

### 8.1 Timebox control and cut line

The following order governs scope reduction if implementation slips:

1. **Protect first:** Gmail/Calendar read integration, the registered Daily Brief workflow, routing policy, one bounded Single Agent case, grounding, schema validation, Harness limits, permissions, trace, and an evaluation report.
2. **Keep small:** two fixed workers and a static Orchestrator, invoked only for the explicitly complex independent-analysis use case. Do not add dynamic planning, recursive delegation, or extra agents.
3. **If time slips:** retain the Multi-agent design and its contracts, but make its live execution optional; keep route-policy tests and the two simpler modes working.
4. **Simplify next:** use manual Daily Brief execution if scheduling is unstable; keep the scheduler as a local convenience only.
5. **Defer first:** UI polish, advanced evaluator automation, dashboards, RAG, and production deployment features.
6. **Never cut:** server-side authorization, secret redaction, bounded execution, explicit failure states, or approval checks for side effects.

---

## 9. Demo Plan and Expected Deliverables

### 9.1 Suggested 8–10 minute demo

1. **Architecture (1 minute):** explain Building Blocks, Runtime Patterns, and Harness; show why Harness wraps rather than follows the other layers.
2. **Routing (1–2 minutes):** submit one known Daily Brief request, one open-ended meeting-investigation request, and one independent cross-source review; show the selected pattern and backend routing reason for each.
3. **Happy paths (2–3 minutes):** run Daily Brief through Workflow; run the investigation through Single Agent; show the Multi-agent route delegating to two isolated workers and reconciling their evidence.
4. **Safety (1 minute):** attempt an unapproved draft action; show `ASK`/denial. Approve one exact draft action and show the audit record. Confirm sending remains unavailable.
5. **Failure handling (1–2 minutes):** inject a repeated tool call, connector failure, or prompt injection; show bounded stop/partial result and trace.
6. **Evaluation (1–2 minutes):** report schema validity, citation/abstention results, baseline-vs-multi-agent quality/cost/latency, one RCA, and gateway status.

### 9.2 Required project artifacts

- Working local demo and source repository with setup instructions.
- Architecture diagram, routing policy/contract, and short Architecture Decision Records for Workflow vs Single Agent vs Multi-agent selection, multi-agent scope, and RAG deferral.
- `morning-brief/SKILL.md`, versioned prompt templates, few-shot examples, and Skill trigger test set.
- MCP server configuration, tool contracts, connector boundaries, and permission matrix.
- Harness configuration, hooks, retry policy, run-state model, and failure taxonomy.
- Evidence schema, citation validator, evaluation dataset, grader rubric, and benchmark report.
- Trace samples for success, partial failure, denied approval, and a limit-triggered run.
- One root-cause analysis linked to a regression test.
- Evaluation Gateway assessment with explicit `PASS`, `FAIL`, or `NOT EVALUATED` per criterion.
- Docker Compose/runbook and a short demo recording or presentation script.

---

## 10. Success Criteria and Reporting Rules

The project is considered a successful L2c → L3a applied demonstration when it delivers a usable end-to-end outcome and can explain the engineering controls with testable evidence — not merely when all listed technologies appear in the repository.

### MVP completion criteria

- The Router selects the expected execution mode for labelled Workflow, Single Agent, Multi-agent, direct-tool, and clarification cases; every run records the selected route and reason.
- A user can run Daily Brief through the deterministic Workflow and receive a source-backed summary from both Gmail and Calendar without unnecessarily spawning agents.
- A user can run one open-ended investigation through a bounded Single Agent loop.
- Connector failure or missing evidence leads to a visible `PARTIAL`/abstention state rather than fabricated content.
- The Skill is discoverable, invoked for the intended task, and tested against should-not-trigger cases.
- MCP tool contracts and arguments are validated by the host; unauthorized operations are rejected server-side.
- The Harness enforces limits, retry rules, permission checks, and explicit stop statuses.
- The two-worker Multi-agent path has bounded delegation and evidence-bearing contracts; it is invoked only for eligible independent subtasks, and its measured quality/cost/latency is reported against a simpler baseline.
- Draft creation requires a user approval bound to the exact action; autonomous sending is unavailable.
- Non-production runs are traceable and at least one injected failure has an RCA and regression test.
- The Evaluation Gateway report distinguishes implemented and tested controls from partial or unevaluated ones.

### Reporting rules

- Do not label a gateway `PASS` based only on code presence; require a passing test run and corresponding evidence.
- Report measured quality, cost, and latency together. Do not claim multi-agent superiority without comparison data.
- Treat evaluator scores as signals and calibrate them against human-labelled examples.
- Pin the model identifier and record the prompt/Skill version used for each evaluation run.
- Mark RAG, production-grade scheduling, enterprise OAuth, and other excluded scope as `NOT IN MVP` rather than implying they are complete.

---

## 11. References

- **GIF.NTG, L2c to L3a Technical Roadmap v9** — especially *Evaluation Gateway Standard* and *How the roadmap connects*.
- Anthropic, *Building Effective Agents*: https://www.anthropic.com/engineering/building-effective-agents
- Anthropic, *Introducing Claude Duet*: https://claude.com/resources/articles/claude-duet
- Anthropic, *Get started with Claude Duet*: https://support.claude.com/en/articles/17631495-get-started-with-claude-duet

---

**Project positioning:** Claude Duet Lite is an evaluation-driven engineering demonstration of a **bounded proactive agent platform with policy-based routing across Workflow, Single Agent, and Multi-agent orchestration**. Its value is not the use of every pattern on every request; it is the ability to select the simplest suitable pattern, enforce it through a shared Harness, and substantiate the decision with evidence, security controls, and measurable quality/cost/latency outcomes within a deliberately constrained 20-day delivery window.
