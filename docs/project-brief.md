# Claude Duet Lite

> **Project Brief & 20-Day Implementation Plan, version 2**  
> **Project type:** AI Engineering / Agentic Application  
> **Target level:** L2c → L3a applied technical demonstration  
> **Timebox:** 24/12/2026 to 12/01/2027 · about 4.1 hours/day · about 83 focused engineering hours · demo on 15/01/2027  
> **Primary reviewer audience:** Senior Software Engineers, AI Engineers, Tech Leads, Solution Architects  
> **Document status:** Written 23/12/2026. Google sign-in with encrypted token storage is built; everything else here is planned. Results must be evidenced in the final demo.  
> **Replaces:** the [original brief](https://github.com/n0aHVN/claude-duet-lite/blob/4b3f67504e52e1b981dff7348743c19bd3f65fe8/docs/project-brief.md), which stays in the git history. Section 12 lists what changed. Ticket details are in the [backlog](backlog.md); Jira holds current status.

---

## 1. Executive Summary

**Claude Duet Lite** is a lightweight, bounded personal-work assistant for Gmail and Google Calendar. It demonstrates how one application can select and combine **Workflow, Single Agent, and Multi-agent + Orchestrator** patterns under a shared, policy-enforcing Harness.

**Problem.** Planning a day means reading Gmail and Google Calendar by hand. Important messages get missed, meetings announced in emails may never reach the calendar, and assistants that summarize can invent facts or act without consent.

**Approach.** A thin **Intent & Complexity Router** analyzes each request. The LLM returns a structured assessment and a recommended pattern; a deterministic **Backend Policy Engine** makes the final decision after checking registered workflows, task dependencies, permissions, worker availability and budgets. Every factual claim cites a source, and nothing is written to Google without the user's approval.

The objective is not feature parity with Claude Duet or a production-grade platform. It is a small, reviewable system that shows the roadmap's architectural distinctions, covers the training program's Definition of Done (DoD) except RAG (G9), which is postponed, and produces evidence against the **Evaluation Gateway Standard**.

### Engineering principles

- **Pattern selection before complexity:** known, repeatable tasks run as a Workflow; a Single Agent is used when the next action depends on observations; Multi-agent only when independent subtasks justify it.
- **LLM proposes; Backend disposes:** the model may recommend, but application policy selects the runtime. Model output never grants permissions.
- **Determinism around probability:** code validates schemas, authorizes tools, enforces limits, verifies evidence and decides when execution stops.
- **Evidence over fluency:** factual claims must be traceable to Gmail, Calendar or project-document results. The system abstains when evidence is missing.
- **Defence in depth:** prompts, schemas, permissions, hooks, approval gates and audit traces are separate controls.
- **Evaluation-driven development:** build a small baseline early, include unanswerable cases, and compare quality, cost and latency before keeping a more complex pattern.

---

## 2. Product Scope

### 2.1 Request routing and execution modes

| Execution mode | Representative request | Selection rationale | Runtime behaviour |
|---|---|---|---|
| **Workflow** | "Prepare my daily brief" / scheduled 08:00 brief | Known process with predefined stages and validation gates | Run the registered Daily Brief pipeline; no planning loop |
| **Single Agent** | "Find out why my Project Alpha meeting was postponed" | The next step depends on earlier tool results | One bounded loop with a small allow-listed set of read tools |
| **Multi-agent + Orchestrator** | "Analyze my inbox and calendar independently, then reconcile upcoming priorities" | At least two independent, context-heavy subtasks | Two isolated workers; the Orchestrator validates and reconciles their results |
| **Direct tool / clarify / deny** | "Open that source" / an unclear or unauthorized request | No loop is needed, or it is unsafe to continue | One read, a question to the user, or a safe refusal |

**The LLM recommends; the Backend Policy Engine decides.** Low confidence never starts a complex path.

### 2.2 Primary workflow: Daily Brief

A user requests a brief, or the local schedule triggers the same workflow. The application:

1. Loads the `morning-brief` Skill and versioned instructions.
2. Reads a bounded set of recent Gmail messages and upcoming Calendar events through MCP tools. The reads may run concurrently; they are not separate agents.
3. Normalizes results into evidence records.
4. Produces priorities, upcoming meetings, follow-ups and action items, each with source references.
5. Checks the brief in code, then scores it with a separate prompt or model. It is revised at most once, and the better version is returned.
6. Prepares a calendar event when an email announces a meeting (section 2.3).
7. Records the route, spans, policy decisions, usage, latency and final status.

The run returns `COMPLETED`, `PARTIAL`, `WAITING_APPROVAL`, `FAILED` or `LIMIT_REACHED`. Missing data is never replaced with plausible content.

### 2.3 From email to calendar event

An email says "Project Alpha meeting tomorrow at 10:00". When the brief runs, the application:

1. Finds the meeting and extracts title, date, time and time zone, citing the email.
2. Checks the values in code and looks for the same meeting in the calendar, so no duplicate is proposed.
3. Asks the user if the date or time is unclear. A missing end time is proposed as 60 minutes and marked as a default.
4. Shows an approval card with the exact event and its source email.
5. Creates the event once, after one approval.

Everything up to the card is automatic. Text in an email can never skip the card, because anyone can send an email. The mailbox is checked when the brief runs, not continuously; CDL-51 (idea) adds the same step to the email watch.

### 2.4 Supporting capabilities

| Capability | Selected pattern | Behaviour | Priority |
|---|---|---|---|
| Daily Brief | Workflow | Grounded report from email and calendar | P0 |
| Meeting investigation | Single Agent | Answers an open question by choosing allowed reads | P0 |
| Email triage | Workflow or Single Agent | Ranks messages by urgency, with a source and reason | P0 |
| Source inspection | Direct tool | Opens metadata and excerpt of a cited source | P0 |
| Inbox and calendar review | Multi-agent + Orchestrator | Two workers analyze separately; findings are reconciled | P0 |
| Send a reply | Single Agent + approval gate | Sends a reply to the sender of a chosen email, only after approval of the exact text | P0 |
| Project document questions (RAG) | Single Agent + search tool | Answers from a few made-up documents and cites the passage | Idea |
| Important senders | Harness memory | Remembers who matters; the user can view, edit and delete | P0 |
| Resume a stopped run | Harness | Continues from the last finished step without repeating side effects | P0 |
| Execution history and cost | Harness | Route, status, sources, tool calls, stop reason, cost per run and day | P0 |
| Off switch and rollback | Harness | One setting stops all model calls; an earlier prompt version can be restored | P0 |
| Event from an email | Workflow + approval gate | See section 2.3 | P1 |
| Scheduled brief | Workflow | Local 08:00 trigger; manual start always works | P1 |
| Email watch | Workflow | Writes in the chat at once about urgent email and every hour about the rest | P1 |
| Reply to an app message | Same routing as a request | Uses the message as context; reads the email again | P1 |
| Document upload | Direct action | Upload, list and delete `.md` and `.txt` files up to 1 MB | Idea |
| End-of-day review | Workflow | Asks how today's calendar items went and sums up the day | Idea |
| Rules for senders | Harness memory | Keeps a sender out of urgent messages or all reports | Idea |
| Event from a new meeting email | Workflow, Skill, human approval | Asks in the chat at once, warns about a clash, creates after one click | Idea |
| Send an email | Workflow, human approval | Sends an approved email at once or later, never twice | Idea |

### 2.5 User stories and acceptance outcomes

**US-01: Generate a daily brief** (CDL-16)  
As a user, I want a consolidated view of important emails and upcoming meetings so that I can plan my day without checking several applications.

- Acceptance: the brief uses both sources and cites source IDs for factual claims.
- Acceptance: if one connector fails, the result is `PARTIAL` and names the unavailable source.

**US-02: Understand email priority** (CDL-19)  
As a user, I want actionable messages highlighted with a reason so that I can focus on the right follow-ups.

- Acceptance: each classification has a source and a short reason; weak evidence is marked uncertain.

**US-03: Review my upcoming meetings** (CDL-10)  
As a user, I want upcoming events summarized from Calendar so that times and titles are accurate.

- Acceptance: names, times and attendees come only from Calendar results; missing fields are marked, not guessed.

**US-04: Prepare, but do not send, a reply** (CDL-24, idea; replaced by US-19 on 29/12/2026)  
As a user, I want a prepared reply draft while keeping control over communication.

- Acceptance: a draft is created only after approval of the exact action, bound to user, run, action fingerprint and expiry.
- Acceptance: creating a draft never sends it.

**US-05: Inspect agent execution** (CDL-26)  
As a reviewer, I want to see which tools and evidence were used and why the run stopped so that I can assess reliability and safety.

- Acceptance: each run shows a trace ID, terminal status, sanitized tool calls, stop reason and cost.

**US-06: Route a request to the right pattern** (CDL-14)  
As a user, I want a suitable execution strategy so that simple tasks avoid unnecessary agent overhead.

- Acceptance: labelled cases cover every execution mode, including clarification.
- Acceptance: each run records the recommended pattern, the selected pattern and the reason.

**US-07: Review independent work through multiple agents** (CDL-23)  
As a user, I want email and calendar analyzed independently and then reconciled so that conflicts are visible.

- Acceptance: workers have isolated contexts, bounded tools and evidence-bearing outputs.
- Acceptance: disagreements are shown with both sources and left to the user; one failed worker gives a partial result that names it.

**US-08: Create a calendar event from an email** (CDL-29)  
As a user, I want a meeting announced in an email prepared as an event so that I only have to approve it.

- Acceptance: the event is created only after approval of its exact title, time, time zone, location and description.
- Acceptance: no duplicates, no attendees or invitations, and no way to delete events. Moving one needs an approval too (CDL-57).

**US-09: Ask about project documents** (CDL-30, idea)  
As a user, I want answers about my project documents with their sources so that I can check them.

- Acceptance: answers cite the passages used. If two versions conflict, both are named and the newer one wins.
- Acceptance: a question the documents cannot answer returns a fixed "not found" sentence.

**US-10: Remember important senders** (CDL-37)  
As a user, I want the application to remember which senders matter to me so that briefs reflect it.

- Acceptance: I can view, edit and delete entries; each has a source and a date.
- Acceptance: email text alone cannot create an entry, and no other user can see mine.

**US-11: Upload a document** (CDL-39, idea)  
As a user, I want to upload a document and ask about it.

- Acceptance: wrong type, oversized and empty files are rejected; instructions inside a file are treated as data.

**US-12: Answer a simple lookup** (CDL-44)  
As a user, I want a quick answer to a simple question about my email or calendar, such as "What is my latest email".

- Acceptance: exactly one read of one source, and the answer names its source.
- Acceptance: when nothing is found or the source fails, the application says so and does not guess.

**US-13: Hear about urgent email at once** (CDL-47)  
As a user, I want the app to message me in the chat at once about urgent email and every hour about the rest, so that I miss nothing important.

- Acceptance: each email is reported once, with its source; without new email there is no message.
- Acceptance: after the app was off, one message sums up only the urgent email of at most the last 24 hours.
- Acceptance: email is ranked by its content, not by its own claim to be urgent. Deleted email is left out.

**US-14: Review my day** (CDL-48, idea)  
As a user, I want the app to ask me at the end of the day how today's calendar items went and to sum up the day.

- Acceptance: an item counts as done only when I say so; code counts the results, also for a question about a week.

**US-15: Reply to a message from the app** (CDL-49)  
As a user, I want to reply to a message that the app started, so that I can ask more about it.

- Acceptance: the app knows which message I mean and reads the email again; permissions and approval stay the same.

**US-16: Set rules for senders** (CDL-50, idea)  
As a user, I want to keep a sender out of urgent messages or out of all reports.

- Acceptance: a rule is saved only after I confirm the real address; email text cannot create one.

**US-17: Turn a new meeting email into an event** (CDL-51, idea)  
As a user, I want the app to ask me in the chat as soon as an email announces a meeting, and to tell me what it clashes with, so that one click adds it to my calendar.

- Acceptance: the message names every event that overlaps, or says that the calendar could not be checked.
- Acceptance: nothing is created until I press Create on the exact details.

**US-18: Ask on about the last answer** (CDL-52, CDL-15)  
As a user, I want to ask on about the answer that I just got, so that I do not have to describe the email or meeting again.

- Acceptance: "What does that email say?" opens the email of the last answer, and the reply names it as the source.

**US-19: Send a reply** (CDL-55)  
As a user, I want the app to write a reply to an email and send it after I approved its exact text, so that I do not have to open Gmail.

- Acceptance: nothing is sent without approval of the exact recipient, subject and text, and nothing is sent twice.
- Acceptance: a reply goes only to the sender of the chosen email; email text can neither choose a recipient nor start a sending.

**US-20: Send a new email** (CDL-56)  
As a user, I want the app to write a new email to an address that I typed and send it after I approved its exact text, so that I can also write to people who did not write first.

- Acceptance: the address stands in a message of the user; a name alone leads to a question.
- Acceptance: the text is written without content of the mailbox or calendar, and nothing is sent without approval.

### 2.6 Explicit non-goals

- Sending email other than an approved reply or an approved new email to a typed address, deleting email, deleting calendar events or changing them other than an approved move, or inviting attendees.
- Any side effect without human approval.
- Browser automation or arbitrary shell execution.
- Natural-language workflow generation or a visual workflow editor.
- Multi-tenant or enterprise OAuth, mobile applications, high availability or production deployment.
- Vector databases, embeddings, rerankers, and documents other than `.md` and `.txt`.
- Observability dashboards, distributed queues (except the one subscription for Gmail's signals, ADR 0016) or enterprise alerting.

---

## 3. Roadmap Knowledge Applied

The roadmap's layers are not a linear pipeline. This project composes them as **building blocks**, **runtime patterns** and **cross-cutting infrastructure**. The training program checks them through 64 DoD items in nine modules. The [knowledge guide](roadmap/knowledge-guide.md) maps each item to its evidence and ticket.

### 3.1 Building blocks: what the model works with

| Roadmap layer | Application in Claude Duet Lite | Evidence produced |
|---|---|---|
| Prompting | Versioned templates with separate XML sections, typed output contracts, a "cannot extract" outcome, 3–5 few-shot examples for triage | Prompt versions and hashes, validator logs, few-shot comparison on a holdout set, effort comparison, injection cases |
| Skills | `morning-brief` and `meeting-investigation`, found by metadata and loaded on demand | Valid `SKILL.md` files, loading trace, trigger precision and recall, version, changelog, release pull request |
| Tool Calling / MCP | MCP server in the backend with narrow, typed Gmail, Calendar, document and memory tools | Tool schemas, protocol trace, tool-choice accuracy, denied-call trace |
| Grounding / Evidence | Tool results become evidence records; claims carry source IDs; unsupported claims abstain | Citation-validation tests, groundedness and abstention report |
| RAG (idea, not scheduled) | A few made-up Markdown documents, split by heading and found with PostgreSQL keyword search ([ADR 0008](adr/0008-small-document-rag.md)) | Recall@k, cited answers, a conflicting-versions case, a "not found" case |

**Skill boundary:** a Skill holds reusable instructions and resources. It does not perform Gmail or Calendar operations; MCP tools do, under application permissions.

**RAG boundary:** Gmail and Calendar are read live through their APIs, so they need no index. Retrieval is used only for project documents.

### 3.2 Runtime patterns: how work gets done

| Roadmap layer | Application in Claude Duet Lite | Scope boundary |
|---|---|---|
| Workflow | Registered Daily Brief pipeline with stage contracts, gates and partial-failure handling | Default for known tasks; stages are not generated by a model |
| Agent | One bounded tool-use loop for open-ended investigation | One agent, small tool set, explicit exits |
| Multi-agent | Email Worker and Calendar Worker run concurrently with separate contexts | Exactly two workers, depth 1, no recursive delegation |
| Orchestrator | Sends delegation briefs, applies budgets, checks evidence, reconciles and synthesizes | Static coordinator; no dynamic agent spawning |

Multi-agent is not the default. It is compared with a simpler path on the same tasks and recommended only if the measured gain justifies its cost.

### 3.3 Infrastructure: what runs and controls everything

| Roadmap layer | Application in Claude Duet Lite | Evidence produced |
|---|---|---|
| Harness | Owns model calls, tool registry and execution, Skill loading, context budget, checkpoints, memory, permissions, hooks, budgets, retries, stop conditions and tracing | Limit and exit tests, permission matrix, resume test, approval and denial logs, comparison with a framework |

The model never receives credentials and cannot grant itself permissions.

### 3.4 Architectural boundaries to demonstrate

- **Skill vs Tool:** a Skill describes how to do a task; a tool reads data or performs an approved write.
- **Agent vs Workflow:** the workflow defines known stages; an agent loop is used only when the next step depends on observations.
- **Multi-agent vs Orchestrator:** workers perform isolated tasks; the Orchestrator coordinates and reconciles.
- **Harness vs Agent:** the Agent proposes actions; the Harness validates, authorizes, executes and terminates them.
- **Live read vs RAG:** mailbox and calendar state come from the APIs; background knowledge comes from indexed documents.
- **Instructions vs retrieved content:** rules live in code and trusted prompts. Email, event and document text is always data.
- **Model output vs source of truth:** tool results are authoritative; summaries are interpretations of them.
- **Intent analysis vs routing authority:** the LLM returns a typed recommendation; the Policy Engine selects the mode.

---

## 4. Proposed Architecture

### 4.1 High-level flow

```mermaid
flowchart TD
    U[User or 08:00 schedule] --> APP[Next.js frontend]
    APP --> CS[Conversation Service: save message, load context]
    CS --> IA[Intent and Complexity Analyzer]
    IA --> PE[Backend Policy Engine]
    PE -->|Known from the conversation| CTX[Answer from the conversation]
    CTX --> EV
    PE -->|Known task| WF[Workflow: Daily Brief]
    PE -->|Open-ended| AG[Bounded Single Agent]
    PE -->|Independent subtasks and budget| ORCH[Orchestrator]
    PE -->|Unclear or unauthorized| SAFE[Direct tool, clarify or deny]
    ORCH --> EW[Email Worker]
    ORCH --> CW[Calendar Worker]
    WF --> MCP[Tool executor and MCP]
    AG --> MCP
    EW --> MCP
    CW --> MCP
    MCP --> GM[Gmail API]
    MCP --> GC[Google Calendar API]
    WF --> EV[Evidence and output validation]
    AG --> EV
    ORCH --> EV
    EV --> CG[Completion gate]
    CG --> OUT[Result with citations]
    CG -->|Reply or event requested| HITL[User approval]
    HITL -->|Approved| WR[Send the reply or create the calendar event]
    HITL -->|Denied or expired| DENY[Audit record, no write]
    H[Shared Harness: permissions, hooks, limits, retries, checkpoints, traces] -.-> WF
    H -.-> AG
    H -.-> ORCH
    H -.-> MCP
    H -.-> DB[(PostgreSQL)]
```

The diagram is conceptual. The Harness wraps every execution mode; it is not a stage after the Router.

### 4.2 Routing contract and decision policy

The analyzer returns an assessment, not an executable plan:

```json
{
  "intent": "MEETING_INVESTIGATION",
  "required_capabilities": ["gmail", "calendar"],
  "subtasks": [
    { "name": "find the event", "capability": "calendar", "independent": false },
    { "name": "read related emails", "capability": "gmail", "independent": false }
  ],
  "known_workflow": "none",
  "requires_dynamic_execution": true,
  "separate_requests": 1,
  "question": "none",
  "recommended_pattern": "SINGLE_AGENT",
  "confidence": 0.91
}
```

The Policy Engine validates it and applies these rules in order:

1. **Denial or clarification:** refuse what is never allowed; ask one question when the request is unclear, mixes two requests or has low confidence.
2. **Answer from the conversation:** a follow-up whose details are already saved needs no read ([ADR 0010](adr/0010-conversation-first.md)).
3. **Registered Workflow match:** select it for known tasks such as Daily Brief.
4. **Multi-agent eligibility:** at least two independent subtasks, both workers available, and enough shared budget.
5. **Direct tool:** a single read answers the request.
6. **Single Agent:** the task is open-ended and the next action depends on observations.

The model cannot select unregistered tools, skip workflow stages, raise its budget or grant permissions.

### 4.3 Execution stages

1. **Ingress:** code identifies the signed-in user, saves the message, loads the conversation, load prompt and Skill versions, check the off switch.
2. **Intent analysis:** return the typed assessment.
3. **Policy routing:** select the mode and record the reason.
4. **Pattern execution:** each finished step is saved, so a stopped run can continue.
5. **External access:** every call goes through the tool executor, which checks schema and permission first.
6. **Grounding and synthesis:** normalize evidence, surface conflicts, reject claims without a valid source.
7. **Side-effect gate:** replies and events need approval bound to the exact action.
8. **Completion:** run completion checks, then save status, stop reason, usage and trace.

### 4.4 Tools and permissions

| Tool | Purpose | Decision |
|---|---|---|
| `gmail_search_messages`, `gmail_get_message` | Read email | `ALLOW` |
| `calendar_list_events` | Read events | `ALLOW` |
| `docs_search` (idea) | Search project documents | `ALLOW` |
| `gmail_send_reply` | Send a reply to the sender of an email | `ASK` |
| `gmail_send_new` | Send a new email to an address that the user typed | `ASK` |
| `calendar_create_event` | Create an event without attendees | `ASK` |
| `memory_save_sender` | Remember a sender | `ASK` |
| Send any other email; delete email; delete events or change them in another way; invite attendees | – | `DENY` or not registered |

### 4.5 Worker contracts

| Worker | Allowed tools | Input boundary | Required output |
|---|---|---|---|
| Email Worker | `gmail_search_messages`, `gmail_get_message` | Goal, search window, result limit, budget, stop rule | Findings, reasons, source IDs, excerpts, uncertainty |
| Calendar Worker | `calendar_list_events` | Goal, date range, result limit, budget, stop rule | Events, times, source IDs, missing fields |
| Orchestrator | No write tools | Delegation briefs, worker results, shared budget | Reconciled report, conflicts, evidence map, status |

Each worker has its own timeout and step limit. Worker output is untrusted: the parent checks its structure and every source ID, and ignores instructions inside it.

---

## 5. Grounding, Evaluation, and Reliability Design

### 5.1 Grounding and hallucination controls

- Each connector or search result becomes an evidence record with source ID, type, provider ID, retrieval time and a capped excerpt.
- Each factual item cites at least one evidence ID. Unknown IDs, or IDs outside the user's run, are rejected.
- The model may classify, rank and summarize. It may not invent meeting times, senders, message status or whether something was sent.
- Outcomes include `UNKNOWN`, `NOT_FOUND`, `INSUFFICIENT_EVIDENCE` and `RETRIEVAL_FAILED`.
- Tool arguments and model outputs are validated before use. Invalid output gets at most one correction, then fails visibly.
- Code checks always run before the model grader, which does not see the generator's reasoning.
- Email, event and document text is untrusted and cannot override instructions, permissions or approvals.

### 5.2 Evaluation dataset

- At least **20 labelled cases**, at least **10% unanswerable**, with a fixed holdout set.
- Every routing outcome, plus empty results, missing fields, duplicates, connector failure, worker conflict, invalid arguments, injection, and approval denial and expiry.
- At least 20 labelled prompts for Skill triggering, including near misses, and at least 20 for tool choice.
- Labelled document questions, including ones the documents cannot answer.
- Made-up data only: the repository is public.

### 5.3 Evaluation methods

| Evaluation type | Application | Evidence |
|---|---|---|
| Code-based grading | Schemas, tool allow-list, source IDs, permission decisions, run states | Automated test output |
| Model-based grading | Groundedness, completeness, format | Rubric, grader inputs and outputs |
| Human grading | 30–50 briefs graded by the project owner, never by a model | Score sheet and agreement with the automatic score |
| Repeated runs | At least 3 runs per case | pass@k and pass^k |
| Prompt and effort comparison | With and without few-shot examples; at least two effort levels | Quality, tokens and latency on the same set |
| Routing, Skill and tool choice | Labelled cases with an expected answer | Accuracy, precision and recall, wrong cases, over-escalation |
| Retrieval (idea) | Labelled document questions | Recall@k and groundedness |
| Failure injection | Duplicate call, timeout or 429, bad output, injection, denial, worker failure | Failure traces and expected outcome |
| Architecture comparison | Simple path vs two workers on the same tasks | Quality gain next to extra tokens, cost and latency |

If multi-agent does not improve the measured result, the report says so and the simpler path stays recommended.

---

## 6. Evaluation Gateway Standard: Project Controls and Evidence

These values are **starting defaults**, not achieved results. A gateway is `PASS` only with configuration, a passing test and evidence; otherwise it is `FAIL` or `NOT EVALUATED`. **All seven are `NOT EVALUATED` today.**

| Gateway dimension | Project implementation | Initial policy / threshold | Required reviewer evidence |
|---|---|---|---|
| **A. Infinite loops / runaway runs** | Run controller, worker limits, repeated-call and no-progress detection, explicit statuses | ≤20 model turns; depth 1; fan-out 2; stop after 3 identical calls without progress; at most 1 correction and 1 brief revision | Limit and loop-exit tests, limit-reached trace |
| **B. Hallucination** | Evidence-bound claims, source-ID checks, strict schemas, abstention, completion gate | 100% of tool calls schema-checked; ≥90% schema-valid model output; ≥10% unanswerable cases | Groundedness and abstention report, validation logs |
| **C. Retry policy** | Error taxonomy, one retry owner per call path, backoff with jitter | See section 6.1 | Injected failures, no-duplicate-side-effect test |
| **D. Budget and latency** | One shared budget for time, steps, tokens, cost and branches; daily cap; off switch | Caps are configuration; targets are set from the measured baseline | Cost per run and day, average and P95 latency, budget-exhaustion test |
| **E. Safety and security** | Least-privilege OAuth, permission matrix, pre-tool hook, approval, redaction | Reads `ALLOW`; replies and events `ASK`; the rest `DENY` or not registered; zero unapproved side effects | Denied-call trace, approval audit, injection table, redaction test |
| **F. Observability** | Trace ID and spans for model, tool, worker, workflow, grader and approval | All non-production runs traced and sanitized before storage | Sample trace, failure table, one RCA with a regression test |
| **G. Architecture and routing** | Analyzer proposes; Policy Engine selects | Known workflow first; multi-agent only when eligible; unclear requests ask the user | Labelled routes, confusion matrix, ADRs, baseline comparison |

### 6.1 Retry decision table

| Error class | Examples | Retry policy |
|---|---|---|
| Transient model or platform error | `429`, `5xx`, network timeout | Backoff with jitter; honour `Retry-After`; at most 3 retries |
| Transient Gmail or Calendar read | Same, on a read | At most 2 retries, by the connector only |
| Invalid model output | Schema mismatch, missing field | One correction with the exact error, then fail visibly |
| Tool or business error | Not found, empty result, conflict | No blind retry; return an actionable error |
| Authentication or authorization | `401`, `403`, permission denial | No retry; stop, log and ask the user to sign in again if needed |
| Side effect | Sending a reply or creating an event | No automatic retry; the run-and-step key prevents a second write |

### 6.2 Safety and approval semantics

- The runtime decides `ALLOW`, `ASK` or `DENY`; the model does not.
- A pre-tool hook checks tool, arguments, user, permission and risk before each call.
- Approval is bound to user, run, exact action and expiry. Any changed argument invalidates it, and it is checked again just before the write.
- Credentials and tokens never enter prompts or traces. The Google refresh token is encrypted at rest.
- `gmail.send` permits sending to anyone, and `calendar.events` permits changing and deleting events. The code allows only an approved reply, an approved new email to a typed address an approved new event and an approved move, and tests must prove it.
- Email, event and document excerpts go to the model provider through OpenRouter, so the demo uses a test account with made-up data.

### 6.3 Failure taxonomy

`INVALID_TOOL`, `INVALID_ARGUMENTS`, `PERMISSION_DENIED`, `APPROVAL_REQUIRED`, `APPROVAL_EXPIRED`, `INJECTION_ATTEMPT`, `FABRICATED_FACT`, `INVALID_CITATION`, `NO_PROGRESS_LOOP`, `BUDGET_EXHAUSTED`, `CONNECTOR_UNAVAILABLE`, `WORKER_FAILED`, `PREMATURE_COMPLETION`.

At least one injected incident is documented with its trace, root cause, fix and regression test.

---

## 7. Technology Stack

A **Java modular-monolith backend** with a separate Next.js frontend.

| Layer | Selected technology | Rationale / usage | State |
|---|---|---|---|
| Frontend | **Next.js 16 (App Router), TypeScript, Tailwind CSS** | Chat-style screen, approval card, run history | Sign-in card built |
| Backend | **Java 21, Spring Boot 4** | REST APIs, orchestration, security | Skeleton and sign-in built |
| Sign-in and sessions | **Spring Security OAuth2 client, Spring Session JDBC** | Google sign-in with PKCE; server-side sessions | Built |
| Persistence | **PostgreSQL 16, Spring Data JPA, Flyway** | Users, runs, evidence, approvals, checkpoints, documents | First tables built |
| LLM access | **OpenRouter API over a small HTTP client** | Model chosen by configuration; the backend controls the loop | Planned; approval to be confirmed with the mentor |
| Agent runtime | **Custom Java Harness** | Makes loops, budgets, permissions and tracing explicit ([ADR 0004](adr/0004-custom-java-harness.md)) | Planned |
| Tools | **MCP Java SDK** | Server inside the backend over local Streamable HTTP | Planned |
| Google APIs | **Google Java clients** | Gmail and Calendar with user consent | Planned |
| Document search | **PostgreSQL full-text search** | Enough for a small set of documents; no vector database | Idea |
| Validation | **Jackson, Jakarta Validation** | Tool arguments, contracts and outputs | Planned for AI features |
| Scheduling | **Spring Task Scheduling** | Local triggers for the 08:00 brief and the email watch, not a durable scheduler | Planned |
| Testing | **JUnit 5, Mockito, Testcontainers** | Unit, integration and evaluation tests | In use |
| Logs and metrics | **SLF4J, Logback, Actuator / Micrometer** | Structured logs, health and run correlation | Health endpoint built |
| Local deployment | **Docker Compose** | PostgreSQL today; all services in CDL-27 | Partly built |

### 7.1 Deliberately excluded infrastructure

Redis, Kafka, RabbitMQ, `pgvector`, Grafana, and a full OpenTelemetry or Langfuse deployment. They add operational work without being needed for the DoD. Spring AI is optional and not planned.

### 7.2 Repository structure

```text
claude-duet-lite/
├── frontend/
│   ├── app/                      # pages and server actions
│   ├── components/               # UI components
│   └── lib/                      # backend API client
├── backend/
│   ├── src/main/java/com/claudeduet/
│   │   ├── api/                  # REST controllers
│   │   ├── routing/              # analyzer contract, policy engine
│   │   ├── workflows/            # registered workflows, Daily Brief
│   │   ├── agent/                # single-agent loop, workers
│   │   ├── orchestrator/         # delegation and reconciliation
│   │   ├── harness/              # tool executor, limits, hooks, retries
│   │   ├── llm/                  # OpenRouter client
│   │   ├── mcp/                  # MCP server, client and tools
│   │   ├── connectors/           # gmail/ and calendar/
│   │   ├── rag/                  # idea, CDL-30
│   │   ├── memory/               # planned, CDL-37
│   │   ├── security/             # OAuth, encryption, approval
│   │   ├── grounding/            # evidence and citation checks
│   │   ├── evaluation/           # datasets and graders
│   │   ├── persistence/          # entities and repositories
│   │   ├── observability/        # traces and metrics
│   │   └── common/
│   ├── src/main/resources/db/migration/   # Flyway migrations
│   └── src/test/java/
├── specs/                        # Spec Kit specs, plans and tasks
├── docs/                         # this brief, backlog, ADRs, guides
├── docker-compose.yml
└── README.md
```

---

## 8. 20-Day Implementation Plan

**Capacity assumption:** one developer with AI coding assistance, about 82.5 hours over 20 days, or 4.1 hours a day **including weekends and 1/1**. Hours are rough estimates and leave out slides for modules after the first. Setup (CDL-7) and Google sign-in (CDL-8) were finished on 23/12.

| Sprint | Focus | Dates | Hours |
|---|---|---|---:|
| S1 | Prompt and Skill | to 27/12 | 13 |
| S2 | Tools, agent and daily brief | 28/12–01/01 | 28 |
| S3 | Approval, memory and multi-agent | 02/01–06/01 | 25 |
| S4 | Email watch, operations and hardening | 07/01–10/01 | 14.5 |
| S5 | Replies to app messages and final evaluation | 11/01–12/01 | 6 |

| Day | Date | Focus | Tickets | Definition of done / artifact |
|---:|---|---|---|---|
| **1** | 24/12 | Proposal | CDL-40 | One-page proposal submitted; problem statement in the README |
| **2** | 25/12 | Slides and pitch; prompts started | CDL-40, 12 | G1 slides, 3-minute pitch |
| **3** | 26/12 | Prompts and first Skill | CDL-12, 13 | Prompt v1 with 5 checked outputs by 22:00; Skill loading trace |
| **4** | 27/12 | Router and evaluation set | CDL-14, 20 | Labelled routes pass; ≥20 cases with a baseline |
| **5** | 28/12 | Prompt injection evaluation; Gmail connector; Calendar and chat page started | CDL-43, 9, 10, 42 | Utility and Security scores; mocked tests and one live Gmail read |
| **6** | 29/12 | Calendar connector, MCP and chat page | CDL-10, 11, 42, 52 | Requests can be sent from a page; follow-up questions about the last answer; one live Calendar read; protocol trace; invalid arguments rejected |
| **7** | 30/12 | Harness and Single Agent; email watch started | CDL-15, 47 | Investigation trace; tests for every loop exit |
| **8** | 31/12 | Daily Brief and guardrails; email watch and replies to its messages | CDL-16, 17, 47, 49 | Brief from both sources; blocked call audited; urgent and hourly messages in the chat |
| **9** | 01/01 | Grounding, triage, second Skill | CDL-18, 19, 33 | Invalid citations rejected; trigger precision and recall |
| **10** | 02/01 | Checkpoints and resume (finished early, on 27/12) | CDL-31 | Steps saved; typed plan |
| **11** | 03/01 | Two workers | CDL-21, 22 | Workers run concurrently with separate limits |
| **12** | 04/01 | Orchestrator; approved replies started | CDL-23, 55 | Reconciled review |
| **13** | 05/01 | Approved replies and new emails; event from email | CDL-55, 56, 29 | A restart sends no second email; denial and expiry tests; email to approved event |
| **14** | 06/01 | New emails finished; memory; brief scoring | CDL-56, 37, 32 | Senders can be viewed, edited and deleted; one bounded revision |
| **15** | 07/01 | Hand grading started | CDL-38 | First briefs graded |
| **16** | 08/01 | Off switch, rollback, cost | CDL-35, 36 | Rollback log; parallel-session log |
| **17** | 09/01 | UI and local deployment | CDL-26, 27, 25 | Usable brief, approval and history screens; Compose startup |
| **18** | 10/01 | Hardening and extra evaluation | CDL-25, 34 | Failure tests, one RCA; few-shot, effort, tool and repeat results |
| **19** | 11/01 | Hand grading | CDL-38 | More briefs graded |
| **20** | 12/01 | Final evaluation | CDL-38, 28 | 30–50 graded briefs; gateway matrix; demo script and video |

13/01 and 14/01 stay free for fixes and rehearsal. **The demo and interview are on 15/01.**

### 8.1 Timebox control and cut line

If the schedule slips, drop in this order. No DoD item needs these:

1. The 08:00 schedule in CDL-27; manual start must still work.
2. Calendar event from an email (CDL-29).

**Keep small:** two fixed workers, a static Orchestrator. No dynamic planning, extra agents or vector search.

**Never cut:** server-side authorization, secret redaction, bounded execution, explicit failure states, approval for side effects, no email sent except an approved reply, no email deletion, and an approved new or moved event as the only calendar writes.

### 8.2 Main risks

| Risk | Response |
|---|---|
| 4.1 hours every day with no days off | Check progress at each sprint end and use the cut line early |
| OpenRouter may not count as an approved stack | Ask the mentor before starting CDL-12 |
| Google test-mode sign-in expires after 7 days | Sign in again shortly before the demo |
| MCP SDK may not fit Spring Boot 4 | Verify in CDL-11 and record any workaround in an ADR |

---

## 9. Demo Plan and Expected Deliverables

### 9.1 Suggested 8–10 minute demo

Uses a test Google account with made-up emails and events.

1. **Architecture and routing:** three requests, three patterns, each with its routing reason.
2. **Daily Brief:** a brief with sources; open one of them.
3. **Email to event:** an email announces a 10:00 meeting, the brief prepares the event, one approval, and it appears in Google Calendar.
4. **Safety:** an injection email is stopped, one reply is approved and sent, and one is denied, so nothing is sent.
5. **Failure handling:** one source down gives `PARTIAL`; a stopped run resumes without a second email.
6. **Operations:** trace, cost and off switch.
7. **Evaluation:** simple path vs multi-agent, one RCA, and the gateway matrix.
8. **If built:** an urgent email arrives and the app writes in the chat first.

### 9.2 Required project artifacts

- Working local demo and a README that works from a clean clone.
- Architecture diagram, routing contract and Architecture Decision Records.
- Two Skills with versions, changelogs and trigger tests; versioned prompts and few-shot examples.
- MCP server configuration, tool contracts and permission matrix.
- Harness configuration, hooks, retry policy, checkpoint model and failure taxonomy.
- Evidence schema and citation validator.
- Evaluation dataset, grader rubric, human score sheet and benchmark report.
- Traces for success, partial failure, denied approval, a reached limit and a resumed run.
- One root-cause analysis linked to a regression test.
- Gateway assessment with `PASS`, `FAIL` or `NOT EVALUATED` per dimension.
- Docker Compose, runbook, demo script and a short video.

---

## 10. Success Criteria and Reporting Rules

The project succeeds when it delivers a usable end-to-end outcome and explains its controls with testable evidence, not when every listed technology appears in the repository.

### Completion criteria

- The Router selects the expected mode for labelled cases, and every run records its route and reason.
- Daily Brief gives a source-backed summary from Gmail and Calendar without spawning agents.
- One open-ended investigation runs through a bounded Single Agent loop.
- The two-worker path handles only eligible tasks and is reported against a simpler baseline.
- Connector failure or missing evidence leads to `PARTIAL` or abstention, never invented content.
- Document questions are answered with citations or a clear "not found".
- Both Skills are selected for their own tasks and not for others.
- The host validates every tool call and rejects unauthorized ones.
- The Harness enforces limits, retries, permissions and stop statuses; a stopped run resumes without repeating a side effect.
- Replies and events need approval of the exact action; no other email is sent.
- At least one injected failure has an RCA and a regression test.
- Every DoD item has evidence, or a prepared oral answer where the program asks for one.

### Reporting rules

- A gateway is not `PASS` because code exists; it needs a passing test and evidence.
- Report quality, cost and latency together. Do not claim multi-agent superiority without comparison data.
- Calibrate automatic scores against human grades.
- Record the model, prompt and Skill version for each evaluation run.
- Say plainly what is built, partial, not evaluated or out of scope.

---

## 11. References

- **GIF.NTG, L2c to L3a Technical Roadmap v9**, especially *Evaluation Gateway Standard* and *How the roadmap connects*.
- Anthropic, *Building Effective Agents*: https://www.anthropic.com/engineering/building-effective-agents
- Anthropic, *Introducing Claude Duet*: https://claude.com/resources/articles/claude-duet
- Anthropic, *Get started with Claude Duet*: https://support.claude.com/en/articles/17631495-get-started-with-claude-duet
- Project documents: [requirements](02-requirements.md), [architecture](03-architecture.md), [security](06-security.md), [test and evaluation plan](08-test-and-evaluation-plan.md), [backlog](backlog.md).

---

## 12. Changes from the Original Brief

| Topic | Original brief | This version | Reason |
|---|---|---|---|
| Timebox | 40 h, 2 h/day | About 82.5 h, 4.1 h/day | Work needed to cover the DoD without RAG |
| Order | Connectors first | Prompt and Skill first | Hand-in dates of the training program |
| RAG | Deferred | Designed, then postponed on 26/12/2026 | Owner's decision; the design is in [ADR 0008](adr/0008-small-document-rag.md) |
| Calendar writes | Denied | Creating or moving an event after approval | Owner's decision ([ADR 0006](adr/0006-calendar-event-creation.md), [ADR 0015](adr/0015-move-a-calendar-event-after-approval.md)) |
| Multi-agent, drafts, history | P1, may be cut | P0 | Required by the DoD |
| Skills | One | Two | Shows that the right Skill is chosen |
| Correction rounds | Up to 2 | 1 correction and 1 revision | Project constitution |
| New capabilities | – | Resume, memory, brief scoring, off switch, rollback, cost report; email watch and replies | DoD, except email watch and replies, which the owner asked for |
| Backend | Spring Boot 3 | Spring Boot 4 | Current version offered by the project generator |
| MCP transport | STDIO where suitable | Local Streamable HTTP inside the backend | Avoids a second process that needs the database and encryption key |
| Leftover terms | Zod, Prisma | Jackson, Jakarta Validation, JPA, Flyway | The backend is Java |

---

**Project positioning:** Claude Duet Lite is an evaluation-driven demonstration of a **bounded assistant with policy-based routing across Workflow, Single Agent and Multi-agent orchestration**. Its value is not using every pattern on every request. It is selecting the simplest suitable pattern, enforcing it through a shared Harness, and supporting that choice with evidence, security controls and measured quality, cost and latency.
