# L2c → L3a Technical Skills Roadmap

> **Extracted from:** [roadmap-knowledge-flow.vercel.app](https://roadmap-knowledge-flow.vercel.app/#roadmap-overview)  
> **Original source:** GIF.NTG L2c → L3a Technical Roadmap v1.1

## Contents

- [Overview](#overview)
- [Building blocks](#building-blocks)
  - [1 · Prompting — reliable, robust model instructions](#1--prompting--reliable-robust-model-instructions)
  - [2 · Skill — reusable agent capabilities](#2--skill--reusable-agent-capabilities)
  - [3 · Tool Calling & MCP — secure external tool integration](#3--tool-calling--mcp--secure-external-tool-integration)
  - [9 · RAG — grounded, permission-aware knowledge retrieval](#9--rag--grounded-permission-aware-knowledge-retrieval)
- [Runtime patterns](#runtime-patterns)
  - [4 · Agent — bounded autonomous execution](#4--agent--bounded-autonomous-execution)
  - [5 · Multi-agent — concurrent agents, isolated responsibilities](#5--multi-agent--concurrent-agents-isolated-responsibilities)
  - [6 · Orchestrator — controlled coordination and synthesis](#6--orchestrator--controlled-coordination-and-synthesis)
  - [7 · Workflow — production-oriented GenAI workflows](#7--workflow--production-oriented-genai-workflows)
- [Infrastructure](#infrastructure)
  - [8 · Harness — the runtime that turns a model into a skill or agent](#8--harness--the-runtime-that-turns-a-model-into-a-skill-or-agent)
- [Applies to all modules](#applies-to-all-modules)
  - [End-to-end architecture: how the nine layers connect](#end-to-end-architecture-how-the-nine-layers-connect)
  - [Choosing the right pattern](#choosing-the-right-pattern)
  - [Evaluation gateway standard & retry decisions](#evaluation-gateway-standard--retry-decisions)

---

## Overview

**L2c → L3a Technical Skills Roadmap v1.1 — knowledge flow** · [web page](https://roadmap-knowledge-flow.vercel.app/#roadmap-overview)

```mermaid
flowchart TB
  subgraph lane1["Baseline"]
    n_l2c["<b>L2c Technical Baseline</b><br/>3 checkpoints · starting point<br/><i>L2c</i>"]
  end
  subgraph lane2["Building blocks"]
    n_prompting["<b>1 · Prompting</b><br/>P01–P03 · instructions to injection<br/><i>Block</i>"]
    n_skill["<b>2 · Skill</b><br/>S01, S03–S07 · SKILL.md lifecycle<br/><i>Block</i>"]
    n_tool["<b>3 · Tool Calling, MCP</b><br/>T01–T03 · schemas to permissions<br/><i>Block</i>"]
  end
  subgraph lane3["Agentic systems"]
    n_agent["<b>4 · Agent</b><br/>A01–A08 · bounded autonomy<br/><i>Pattern</i>"]
    n_multi["<b>5 · Multi-agent</b><br/>M01–M03 · parallel, isolated<br/><i>Pattern</i>"]
    n_orch["<b>6 · Orchestrator</b><br/>O01–O03 · coordinate + synthesise<br/><i>Pattern</i>"]
  end
  subgraph lane4["Production runtime"]
    n_workflow["<b>7 · Workflow</b><br/>W01–W03 · chains to shipped<br/><i>Pattern</i>"]
    n_harness["<b>8 · Harness</b><br/>H01–H02 · the runtime<br/><i>Infra</i>"]
  end
  subgraph lane5["Grounding → L3a"]
    n_l3a["<b>L3a specialist</b><br/>shipped GenAI solution<br/><i>L3a</i>"]
    n_rag["<b>9 · RAG</b><br/>R01–R02 · retrieve, cite, abstain<br/><i>Block</i>"]
  end
  subgraph lane6["Applies to all modules"]
    n_arch["<b>End-to-end architecture</b><br/>how the nine layers connect<br/><i>Map</i>"]
    n_chooser["<b>Choosing the right pattern</b><br/>start simple, escalate on evidence<br/><i>Guide</i>"]
    n_gate["<b>Evaluation gateway standard</b><br/>loops · hallucination · retries<br/><i>Standard</i>"]
    n_principles["<b>Architect principles</b><br/>simplicity · determinism · evals<br/><i>Rules</i>"]
  end
  n_l2c ==>|"learning path"| n_prompting
  n_prompting ==> n_skill
  n_arch --> n_chooser
  n_chooser --> n_gate
  n_gate --> n_principles
  n_principles -.->|"guides every design"| n_l3a
  n_skill ==> n_tool
  n_tool ==> n_agent
  n_agent ==> n_multi
  n_multi ==> n_orch
  n_orch ==> n_workflow
  n_workflow ==> n_harness
  n_harness ==> n_rag
  n_rag ==>|"exit evidence"| n_l3a
```

#### How to read this map

- Each box is one roadmap module (the learning order from L2c to L3a); click a box with a corner mark to open its flow and technical checkpoints
- Each module page lists every checkpoint (concept, definition, how it works, case study, artifact, core knowledge, anti-patterns, key points), its outcome checklist and its evaluation gateway
- The bottom lane holds the standards that apply to every module

#### Three categories (not a sequential pipeline)

- **Building blocks** — Prompting · Skill · Tool Calling/MCP · RAG: instructions, procedures, capabilities, evidence
- **Runtime patterns** — Agent · Multi-agent · Orchestrator · Workflow: loops, delegation, coordination, stages
- **Infrastructure** — Harness: the runtime around every pattern; no agent, orchestrator or workflow runs without one

#### Roadmap sequence

- L2c Technical Baseline (3) → 1 Prompting (3) → 2 Skill (6) → 3 Tool Calling, MCP (3) → 4 Agent (8) → 5 Multi-agent (3) → 6 Orchestrator (3) → 7 Workflow (3) → 8 Harness (2) → 9 RAG (2)
- Then: architecture workflow and the evaluation gateway standard
- Additional learning checkpoints are proposed guidance, not official Anthropic certification criteria

#### Notes on the map

- **L2c Technical Baseline** — The roadmap starts from the L2c technical baseline (3 checkpoints) and climbs to the L3a specialist level. This file lists the baseline in the roadmap bar but does not spell out its checkpoints. Reference: GIF.NTG AI Assessment Framework, L2c and L3a sheets.
- **L3a specialist** — The target level: a deployed GenAI solution that addresses a real user need (W03), with tests, owner, kill switch, rollback and a demonstration.
- **Architect principles** — Simplicity first; determinism around probability; evaluation-driven development; fail closed and visibly; defence in depth; measure the trade-off (quality, cost, latency, risk).

---

## Building blocks

### 1 · Prompting — reliable, robust model instructions

> **Expected outcome:** Reliable and robust model instructions. **Checkpoints:** P01 Instruction and context design; P02 Few-shot examples; P03 Prompt robustness. **Exit gate:** ≥90% schema-valid outputs on the evaluation set (team-defined threshold); measurable gain over the previous prompt version on the holdout set.

[Web page](https://roadmap-knowledge-flow.vercel.app/#roadmap-m1)

```mermaid
flowchart TB
  subgraph lane1["Design"]
    n_p01["<b>P01 · Instruction + context</b><br/>task, context, constraints, format<br/><i>Concept</i>"]
    n_p02["<b>P02 · Few-shot examples</b><br/>3–5 diverse &lt;example&gt; cases<br/><i>Concept</i>"]
  end
  subgraph lane2["Prove"]
    n_p03["<b>P03 · Prompt robustness</b><br/>injection matrix, code-enforced rules<br/><i>Concept</i>"]
    n_validate["<b>Validate the output</b><br/>schema check before downstream use"]
  end
  subgraph lane3["Gate"]
    n_fail["<b>Fail visibly</b><br/>no open-ended self-correction"]
    n_gate["<b>Evaluation gateway</b><br/>≥90% schema-valid · holdout gain"]
    n_next["<b>Next: 2 · Skill</b><br/>reusable agent capabilities"]
  end
  n_p01 --> n_p02
  n_p02 --> n_p03
  n_p03 --> n_validate
  n_validate -->|"valid"| n_gate
  n_gate ==>|"pass"| n_next
  n_validate -.->|"still invalid after 2 tries"| n_fail
  n_validate -.->|"refine prompt"| n_p01
```

#### Expected outcome

- Reliable and robust model instructions.

#### P01 · Instruction and context design

- **Concept:** Prompt composition
- **Definition:** Instructions and context constrain model output.
- **Apply when:** Structured generation.
- **How it works:** Task, context, constraints and output format guide the model response.
- **Case study:** Extract acceptance criteria as JSON.
- **Best practice:** Use explicit, testable instructions.
- **Core knowledge:** System prompt vs user turn; XML tags to separate instructions, context and data; long documents first, question last; state the reason behind each constraint; positive instructions (“do X”) rather than only prohibitions.

#### P02 · Few-shot examples

- **Concept:** In-context examples
- **Definition:** Examples communicate desired behavior.
- **Apply when:** Inconsistent output formatting.
- **How it works:** Representative examples guide model patterns; fixed evaluations compare revisions.
- **Case study:** Classify bug reports.
- **Best practice:** Use diverse examples and holdout cases.
- **Core knowledge:** 3–5 diverse examples wrapped in `<example>` tags; examples match the exact output format; examples kept separate from instructions; step-by-step reasoning or extended thinking for reasoning-heavy tasks.

#### P03 · Prompt robustness

- **Concept:** Instruction boundary protection
- **Definition:** Untrusted text must not override trusted instructions.
- **Apply when:** Document and tool-output processing.
- **How it works:** Trusted instructions remain separate from data; adversarial tests and validators detect overrides.
- **Case study:** Malicious instruction inside retrieved ticket.
- **Best practice:** Validate structured outputs and test injections.
- **Core knowledge:** Direct vs indirect prompt injection; jailbreak vs injection; the “lethal trifecta” (private data + untrusted content + an outbound channel); allow-lists and output validation.

#### Evaluation gateway · Prompting

- **Gate criteria (exit to next module):** ≥90% schema-valid outputs on the evaluation set (team-defined threshold); measurable gain over the previous prompt version on the holdout set.
- **Infinite-loop guard:** Re-prompt-on-validation-error happens at most once or twice, then the call fails visibly — no open-ended self-correction loops.
- **Hallucination guard:** Prompt allows “unknown / not in context”; answers that use supplied documents quote or cite them; evaluation includes questions with no answer in context.
- **Max-retries policy:** Malformed output: re-prompt with the exact validation error, max 2 attempts; never resend an identical prompt expecting a different result.
- **Senior AI architect key point:** Prompts are code: versioned, reviewed, evaluated, pinned to a model. Security rules live in code and permissions, not in prose.

#### Module outcome checklist · Prompting

- [ ] Writes prompts with separated instructions, context and data (XML tags) and an explicit output contract (P01).
- [ ] Builds a diverse few-shot set and proves improvement on an unchanged holdout set (P02).
- [ ] Runs an injection test matrix and documents which controls are code-enforced (P03).
- [ ] Validates structured output with a schema before any downstream use.

#### Diagram notes

- **Validate the output** — Structured output is validated with a schema or validator, not trusted because it reads fluently. On failure: re-prompt with the exact validation error, at most twice, then fail visibly.
- **Fail visibly** — Infinite-loop guard: re-prompt on validation error happens once or twice, then the call fails with an explicit status. Never resend an identical prompt expecting a different result.

### 2 · Skill — reusable agent capabilities

> **Expected outcome:** Reusable agent capabilities. **Checkpoints:** S01 Agent Skill anatomy; S03 Skill testing and safety; S04 Description and trigger engineering; S05 Skill runtime: tools, scripts and permissions; S06 Skill instructions: workflows, checklists and feedback loops; S07 Skill distribution and lifecycle. **Exit gate:** Trigger precision and recall meet the team threshold on ≥20 labelled prompts; outcome score beats baseline; peer review signed off scripts and permissions.

[Web page](https://roadmap-knowledge-flow.vercel.app/#roadmap-m2)

```mermaid
flowchart TB
  subgraph lane1["Author the skill"]
    n_s01["<b>S01 · Skill anatomy</b><br/>SKILL.md, name, description<br/><i>Concept</i>"]
    n_s06["<b>S06 · Instructions</b><br/>workflow, checklist, loop cap<br/><i>Concept</i>"]
    n_s04["<b>S04 · Triggers</b><br/>the description routes<br/><i>Concept</i>"]
  end
  subgraph lane2["Runs inside the agent"]
    n_s05["<b>S05 · Runtime</b><br/>scripts via host tools<br/><i>Concept</i>"]
    n_load["<b>Three-tier loading</b><br/>metadata → SKILL.md → files"]
  end
  subgraph lane3["Test and govern"]
    n_s03["<b>S03 · Testing + safety</b><br/>vs baseline, negative cases<br/><i>Concept</i>"]
    n_s07["<b>S07 · Distribution</b><br/>owner, version, review, retire<br/><i>Concept</i>"]
  end
  subgraph lane4["Gate"]
    n_gate["<b>Evaluation gateway</b><br/>precision/recall · beats baseline"]
  end
  n_s01 --> n_s06
  n_s06 --> n_s04
  n_s04 -->|"activates"| n_s05
  n_s05 --> n_s03
  n_s03 --> n_s07
  n_s07 -->|"release"| n_gate
  n_s05 -.->|"loads in tiers"| n_load
  n_s03 -.->|"trigger tests fail: narrow scope"| n_s04
```

#### Expected outcome

- Reusable agent capabilities.
- Note: the module checklist also lists S02 (three-tier loading trace); the checkpoint text for S02 is not in this file.

#### S01 · Agent Skill anatomy

- **Concept:** Skill packaging
- **Definition:** SKILL.md provides reusable procedural knowledge.
- **Apply when:** Repeated specialist tasks.
- **How it works:** Metadata enables discovery; the skill body and references provide procedures when needed.
- **Case study:** Code-review skill.
- **Best practice:** Keep scope clear and trigger description specific.
- **Core knowledge:** name: 1–64 chars, lowercase a–z, 0–9 and hyphens, no leading, trailing or consecutive hyphens, must equal the folder name; description: non-empty, ≤1,024 chars, states what the skill does and when to use it; body: procedures, decision points, examples, links to resources.

#### S03 · Skill testing and safety

- **Concept:** Reusable skill quality
- **Definition:** Skills need repeatable checks and review.
- **Apply when:** Before team distribution.
- **How it works:** Regression tests, negative cases and version control catch unsafe or broken behavior.
- **Case study:** Deployment skill refuses invalid environment.
- **Best practice:** Minimize privileges and review scripts.
- **Core knowledge:** Evaluation-driven skill development: baseline without the skill → minimal skill → measure → iterate; trigger evaluations (should / should-not); outcome evaluations; supply-chain review of scripts and dependencies.

#### S04 · Description and trigger engineering

- **Concept:** Skill discovery and activation
- **Definition:** The description is the routing signal: the agent decides to load a skill by matching the user task against every installed skill’s name and description.
- **Apply when:** Skills that never fire, fire on the wrong task, or compete with similar skills.
- **How it works:** At startup the agent sees only metadata. It reasons over the descriptions and activates the best match. Explicit invocation (for example a slash command in Claude Code) bypasses matching.
- **Case study:** A jmeter-plan-review skill fires for “review my .jmx thread groups” but stays silent for “explain load testing”.
- **Best practice:** Description formula: what it does + when to use it (file types, verbs, domain nouns, user phrasings) + when not to use it if a sibling skill is close.

#### S05 · Skill runtime: tools, scripts and permissions

- **Concept:** Execution environment of a skill
- **Definition:** A skill does not run by itself; the host agent reads it and executes its scripts through tools it already has (file read, shell, code execution). The skill’s power equals the agent’s tool permissions.
- **Apply when:** Skills that ship scripts, call CLIs, or need network or file-system access.
- **How it works:** Agent loads SKILL.md → follows instructions → runs scripts/x.py via a shell / code-execution tool → only stdout/stderr enters context. In Claude Code, allowed-tools can pre-approve listed tools while the skill is active; on the Claude API, skills run inside the code-execution container.
- **Case study:** A PDF skill runs scripts/fill_form.py; a deploy skill must not have network access to production.
- **Best practice:** Choose the degree of freedom deliberately: high (prose guidance) for judgement tasks, medium (pseudocode / parameterised script) for preferred patterns, low (exact script, no deviation) for fragile or destructive operations.

#### S06 · Skill instructions: workflows, checklists and feedback loops

- **Concept:** Procedural design inside SKILL.md
- **Definition:** The body of SKILL.md encodes how an expert performs the task: ordered steps, decision points, validation loops and output templates.
- **Apply when:** Multi-step tasks where quality depends on following the procedure in order.
- **How it works:** Instructions give a checklist the agent copies and ticks off; a validate → fix → re-validate loop with a hard cap; templates in assets/ fix output shape; examples show input → output pairs.
- **Case study:** Test-case generation skill: parse requirement → draft cases → run schema validator → fix errors (max 3 rounds) → render template.
- **Best practice:** Write for a capable colleague: concise, consistent terminology, no time-sensitive statements, one recommended default rather than a menu of options.

#### S07 · Skill distribution and lifecycle

- **Concept:** Skill as a governed team asset
- **Definition:** Skills are versioned, owned, reviewed and retired like code.
- **Apply when:** Sharing skills across a team, repository or organisation.
- **How it works:** Locations depend on the client: personal (e.g. \~/.claude/skills/), project (.claude/skills/ in the repo), plugin or marketplace bundles, uploads in Claude apps, or API-managed skills. Changes go through PR review and evaluation before release.
- **Case study:** Team publishes api-contract-testing v1.2 via the repo; v1.1 is deprecated after evaluations show the new description improves trigger precision.
- **Best practice:** Owner per skill, semantic version in metadata, changelog, evaluation results attached to each release, deprecation policy.

#### Skill deep dive · folder anatomy

- **api-contract-testing/** — folder name equals the name field
- SKILL.md — REQUIRED: YAML frontmatter + instructions
- **scripts/** — optional executable helpers; their output enters context, not their source
- **references/** — optional, loaded on demand, one level deep
- **assets/** — optional templates, fixtures, static files

#### Skill deep dive · SKILL.md template

- Frontmatter: name, description (what + when + “not for …”), license, compatibility, metadata (owner, version), allowed-tools (experimental)
- Workflow checklist: locate spec (ask if missing, never invent endpoints) → run scripts/validate_schema.py → fix and re-run (max 3 rounds, then report) → fill assets/report-template.md
- Rules: cite spec path and line for every failed assertion; read references/ only for specific questions

#### Skill deep dive · frontmatter rules

- name (required): 1–64 chars; lowercase letters, digits, hyphens; no leading, trailing or consecutive hyphens; equals folder name
- description (required): 1–1,024 chars; what + when; third person; trigger keywords
- license, compatibility, metadata: optional
- allowed-tools: optional; space-separated pre-approved tools; experimental, client-dependent
- Clients may add their own fields; keep the portable core spec-compliant

#### Where a skill sits among related components

- **Skill** — instructions + scripts + resources; metadata always, body on activation; triggered by model or user; for reusable procedures
- CLAUDE.md / AGENTS.md — project memory; every session; automatic; conventions for every task
- **Slash command** — saved prompt; when typed; user; repeatable prompts
- **Subagent** — own context, prompt and tools; when delegated; isolated research, review, parallel work
- **MCP server** — tools, resources, prompts; model calls tools; access to external systems
- **Hook** — deterministic handler on lifecycle events; never in context; enforcement: block, validate, log
- **Plugin** — bundle of skills, commands, agents, hooks, MCP config; for distributing to a team

#### Rules of thumb

- Knowledge or procedure? → Skill. Access to a system? → MCP / tool. Must always happen? → Hook, not an instruction
- Applies to every task in the repo? → CLAUDE.md. Applies to one kind of task? → Skill
- Needs a clean context or parallelism? → Subagent, which can itself use skills

#### Evaluation gateway · Skill

- **Gate criteria (exit to next module):** Trigger precision and recall meet the team threshold on ≥20 labelled prompts; outcome score beats baseline; peer review signed off scripts and permissions.
- **Infinite-loop guard:** Every validate → fix loop in SKILL.md states a maximum (e.g. 3 rounds) and what to report when the cap is reached; no reference chains that make the agent read files in circles.
- **Hallucination guard:** Instructions tell the agent to ask or stop when required inputs are missing (“do not invent endpoints, paths or field names”); scripts return real data instead of letting the model guess.
- **Max-retries policy:** Script failures return actionable errors; agent may retry a script at most 2 times with changed input; destructive scripts are never retried automatically.
- **Senior AI architect key point:** A skill is a prompt plus code running with the agent’s privileges — review it like both. Smallest skill that beats baseline wins.

#### Module outcome checklist · Skill

- [ ] Produces a spec-valid skill folder (name rules, description ≤1,024 chars, folder name matches) (S01).
- [ ] Shows a three-tier loading trace and keeps SKILL.md under the recommended size (S02).
- [ ] Passes trigger tests (should / should-not) and beats a no-skill baseline on outcome evaluations (S03, S04).
- [ ] Documents the permission scope and degree of freedom for every script (S05).
- [ ] SKILL.md contains bounded feedback loops and a default workflow (S06).
- [ ] Skill has an owner, version, changelog and release evaluation (S07).

#### Diagram notes

- **Three-tier loading** — Level 1: name and description are always in context. Level 2: SKILL.md is loaded when the skill is activated. Level 3: references, scripts and assets are read or run on demand; only script output enters context.

### 3 · Tool Calling & MCP — secure external tool integration

> **Expected outcome:** Secure external tool integration. **Checkpoints:** T01 Tool schemas; T02 MCP architecture; T03 MCP permissions. **Exit gate:** Tool-selection accuracy and argument validity meet the threshold on a labelled set; denied-call test passes; no credential appears in any trace.

[Web page](https://roadmap-knowledge-flow.vercel.app/#roadmap-m3)

```mermaid
flowchart TB
  subgraph lane1["Model proposes"]
    n_propose["<b>Model requests a tool</b><br/>tool name + typed arguments"]
    n_next["<b>Model reads the observation</b><br/>continue or finish"]
  end
  subgraph lane2["Host / harness validates"]
    n_validate["<b>T01 · Validate against schema</b><br/>name, inputs, errors<br/><i>Concept</i>"]
    n_perm["<b>T03 · allow / ask / deny</b><br/>authorization in host + server<br/><i>Concept</i>"]
    n_denied["<b>Denied → is_error</b><br/>logged, never retried blind"]
    n_result["<b>tool_result or is_error</b><br/>concise, actionable, untrusted"]
  end
  subgraph lane3["MCP server executes"]
    n_exec["<b>T02 · MCP server runs it</b><br/>JSON-RPC over stdio / HTTP<br/><i>Concept</i>"]
  end
  subgraph lane4["Gate"]
    n_gate["<b>Evaluation gateway</b><br/>selection accuracy · denied-call test"]
  end
  n_propose --> n_validate
  n_validate -->|"valid"| n_perm
  n_perm -->|"allowed (ask → human)"| n_exec
  n_exec --> n_result
  n_result --> n_next
  n_next ==>|"measure"| n_gate
  n_validate -.->|"invalid args"| n_denied
  n_perm -.->|"deny"| n_denied
  n_denied -.-> n_result
```

#### Expected outcome

- Secure external tool integration.

#### T01 · Tool schemas

- **Concept:** Function calling
- **Definition:** Models request typed operations through a host.
- **Apply when:** External lookups and actions.
- **How it works:** The model selects a tool and arguments; host validates, executes and returns observations.
- **Case study:** Look up issue status.
- **Best practice:** Use precise descriptions and validated inputs.
- **Core knowledge:** tool_use → tool_result cycle; stop_reason: tool_use; tool_choice (auto, any, a named tool, none); parallel tool calls; is_error results; strict schema mode where the platform supports it.

#### T02 · MCP architecture

- **Concept:** Standardized tool integration
- **Definition:** MCP connects clients to servers exposing tools and resources.
- **Apply when:** Cross-tool integrations.
- **How it works:** Clients discover server capabilities and invoke operations via a shared protocol.
- **Case study:** Issue search MCP server.
- **Best practice:** Document contracts and separate authorization.
- **Core knowledge:** Host / client / server roles; JSON-RPC 2.0 messages; transports: stdio (local) and Streamable HTTP (remote); server primitives: tools, resources, prompts; client primitives: sampling, roots, elicitation; capability negotiation at initialisation.

#### T03 · MCP permissions

- **Concept:** Access boundary
- **Definition:** Credentials and authorization protect tool operations.
- **Apply when:** Sensitive enterprise systems.
- **How it works:** Permission checks reject unauthorized calls; sensitive operations are audited.
- **Case study:** Read-only connector rejects deletion.
- **Best practice:** Least privilege and secure token handling.
- **Core knowledge:** OAuth 2.1 for remote HTTP servers; token audience binding (no token passthrough); confused-deputy risk; per-tool scopes; allow / ask / deny permission rules in the host.

#### Evaluation gateway · Tool Calling, MCP

- **Gate criteria (exit to next module):** Tool-selection accuracy and argument validity meet the threshold on a labelled set; denied-call test passes; no credential appears in any trace.
- **Infinite-loop guard:** Host rejects repeated identical calls beyond a limit; tools never call back into the model in a cycle without a depth cap.
- **Hallucination guard:** Unknown tool names and invalid arguments fail schema validation (strict mode where available); tool results, not model text, are the source of truth for external state.
- **Max-retries policy:** Transient errors (429, 529, 5xx, timeout): exponential backoff with jitter, honour retry-after, max 3; validation errors: return is_error with the reason, model may correct once or twice; auth errors: no retry, escalate.
- **Senior AI architect key point:** Tools are the agent’s API — design for the model’s ergonomics, enforce authorization server-side, and treat every tool response as untrusted input.

#### Module outcome checklist · Tool Calling, MCP

- [ ] Designs tool schemas with clear names, descriptions, typed inputs and actionable errors (T01).
- [ ] Configures an MCP server and explains host / client / server, transports and primitives (T02).
- [ ] Threat-models a connector and demonstrates a denied unauthorised call (T03).
- [ ] Measures tool-selection accuracy on a labelled set.

#### Diagram notes

- **Model requests a tool** — The model selects a tool and arguments (stop_reason: tool_use). It never runs anything itself; the host validates, executes and returns observations.
- **Model reads the observation** — The observation is appended and the loop continues. The host rejects repeated identical calls beyond a limit, and tools never call back into the model in a cycle without a depth cap.
- **Denied → is_error** — Authorization is decided by server and host policy, never by the model. A denied or invalid call becomes an is_error result with the reason; auth errors are not retried and are escalated.
- **tool_result or is_error** — Return actionable errors and concise results. Treat every tool response as untrusted input; the tool result, not model text, is the source of truth for external state.

### 9 · RAG — grounded, permission-aware knowledge retrieval

> **Expected outcome:** every module gateway enforces the same reliability controls, in code, with evidence. **Checkpoints:** R01 Retrieval pipeline; R02 Groundedness evaluation. RAG = retrieve relevant chunks of trusted documents, augment the prompt, generate with citations — the storage alone is not RAG.

[Web page](https://roadmap-knowledge-flow.vercel.app/#roadmap-m9)

```mermaid
flowchart TB
  subgraph lane1["Prepare the knowledge (offline)"]
    n_corpus["<b>Approved corpus</b><br/>trusted documents only"]
    n_text["<b>Convert to text</b><br/>PDFs and documents"]
    n_chunk["<b>Chunk + keep source ID</b><br/>file, page or section"]
    n_index["<b>Embed + index</b><br/>vector + BM25 keyword"]
  end
  subgraph lane2["Per question (R01)"]
    n_q["<b>User question</b><br/>needs external or changing knowledge"]
    n_retrieve["<b>R01 · Retrieve top-k</b><br/>metadata filters, chunk IDs<br/><i>Concept</i>"]
    n_rerank["<b>Rerank (optional)</b><br/>reorder by relevance"]
    n_gen["<b>Augment + generate</b><br/>answer only from chunks, cite each"]
  end
  subgraph lane3["Evaluate (R02)"]
    n_r02["<b>R02 · Groundedness eval</b><br/>recall@k · faithfulness · citations<br/><i>Concept</i>"]
    n_abstain["<b>Abstain: not found</b><br/>instead of guessing"]
  end
  n_corpus --> n_text
  n_text --> n_chunk
  n_chunk --> n_index
  n_index -->|"search"| n_retrieve
  n_retrieve --> n_rerank
  n_rerank --> n_gen
  n_q ==>|"question"| n_retrieve
  n_gen -.->|"score"| n_r02
  n_gen -.->|"no supporting chunk"| n_abstain
```

#### Expected outcome

- every module gateway enforces the same reliability controls, in code, with evidence.

#### RAG basics

- RAG = retrieve the most relevant pieces of trusted documents, augment the prompt with them, then generate an answer based on those pieces, with citations
- Why: a model only knows its training data; RAG gives it current, private facts and lets a reviewer check where each answer came from — an open-book exam
- Retrieve the relevant parts, not whole files; sending every document is not RAG
- The quality of the answer can never be better than the quality of what was retrieved: most RAG work is good documents, good chunks and good search

#### Misconception: “RAG is where we store our PDFs and rules”

- Storage is only the corpus; it becomes RAG when each question retrieves relevant parts and the model answers from them with citations
- Files must be prepared: converted to text, chunked, each chunk keeping its source
- Mandatory rules (security, coding standards, output format) belong in the system prompt, CLAUDE.md, SKILL.md or code — retrieval can miss a chunk

#### Basic terms

- **Corpus** — the approved documents the system may search
- **Chunk** — a small piece of a document stored with its source ID
- **Embedding** — numbers representing a chunk’s meaning
- **Index** — searchable store (vector for meaning, keyword for exact words)
- **Retriever** — takes a question, returns the best chunks
- **Top-k** — how many chunks are returned (for example 3)
- **Reranker** — optional second step that re-orders chunks
- **Augmented prompt** — the question plus retrieved chunks
- **Grounding / citation** — answer uses only the chunks and names the supporting chunk
- **Abstain** — “not found in the documents” instead of guessing

#### Two basic shapes

- Classic RAG (pipeline): code always retrieves once, then calls the model with the chunks — Q&A assistants, workflows, predictable questions
- Agentic RAG (retrieval as a tool): the agent calls a search tool when it needs facts and may search again with a better query — investigations, multi-step questions

#### The same idea inside a skill and an agent

- Skill, small corpus: documents in references/; SKILL.md says which file to read for which question
- Skill, larger corpus: a search script in scripts/ prints top chunks with IDs, e.g. python scripts/search_runbooks.py "Kong 504"
- Agent: a search tool (custom or MCP) such as search_runbooks(query, top_k=3) returning {id, text}; the agent decides when to call it

#### R01 · Retrieval pipeline

- **Concept:** Grounded generation
- **Definition:** Retrieved evidence augments model context.
- **Apply when:** Knowledge-intensive questions.
- **How it works:** Documents are chunked, indexed, retrieved and cited in model answers.
- **Case study:** Onboarding knowledge assistant.
- **Best practice:** Preserve source provenance.
- **Core knowledge:** Chunking strategy (size, overlap, structure-aware); dense embeddings + BM25 hybrid search; contextual chunk enrichment; reranking; top-k selection; metadata filters.

#### R02 · Groundedness evaluation

- **Concept:** Retrieval quality
- **Definition:** Retrieval and answer accuracy are assessed separately.
- **Apply when:** Before knowledge assistant release.
- **How it works:** Labeled queries reveal irrelevant passages, unsupported answers and missing citations.
- **Case study:** Abstain when policy is absent.
- **Best practice:** Test unanswerable cases.
- **Core knowledge:** Retrieval metrics: recall@k, precision@k, MRR; generation metrics: faithfulness / groundedness, answer relevance, citation accuracy; abstention rate on unanswerable questions.

#### Module outcome checklist · RAG

- [ ] **Concept:** names the concept of R01 (grounded generation) and R02 (RAG evaluation).
- [ ] **Definition:** defines RAG as a retrieve → augment → generate process over a knowledge source (not the document store itself) and explains how a RAG system is evaluated, in their own words.
- [ ] **Situation to apply:** identifies when RAG is needed for a skill or agent, and when classic or agentic RAG fits better.
- [ ] **Case study:** walks through the R01 and R02 case studies and explains the role of retrieval and citations in each.
- [ ] Applies to all modules

#### Diagram notes

- **Approved corpus** — The storage is only the knowledge source. A folder of PDFs is not RAG by itself; it becomes RAG when, for each question, the system finds the relevant parts, puts them in the prompt and the model answers from them with citations.
- **Convert to text** — Files must be prepared before they can be retrieved: PDFs and documents are converted to text.
- **Chunk + keep source ID** — Split into chunks (size, overlap, structure-aware), each keeping its source so answers can be checked. Avoid fixed-size chunks that split tables or code, and chunks without source IDs.
- **Embed + index** — Embeddings represent a chunk’s meaning; the index is the searchable store (vector index for meaning, keyword index for exact words). Contextual chunk enrichment plus hybrid search and reranking markedly reduces retrieval failures.
- **User question** — Use RAG when external or changing knowledge improves the task. Rules that must always apply do not belong in RAG: put them in the system prompt, CLAUDE.md, SKILL.md or enforce them in code.
- **Rerank (optional)** — An optional second step that re-orders retrieved chunks by relevance. Return a small top-k (for example 3), not dozens of chunks stuffed into context.
- **Augment + generate** — The augmented prompt is the question plus the retrieved chunks. The answer uses only the chunks and names which chunk supports each claim; return chunk IDs and require every claim to cite one.
- **Abstain: not found** — Explicitly allow “not found in the sources” — models fabricate more when abstaining is not permitted. Test unanswerable cases and misleading documents.

---

## Runtime patterns

### 4 · Agent — bounded autonomous execution

> **Expected outcome:** Bounded autonomous execution. **Checkpoints:** A01 Agent loop; A02 Planning and state; A03 Agent evaluation; A04 Agent runtime and tool belt; A05 Context engineering and memory; A06 Guardrails: hooks, permissions and human-in-the-loop; A07 Subagents; A08 Agent observability and failure modes. **Exit gate:** pass^k at the agreed level on capability tasks; regression suite green; zero unapproved irreversible actions; cost and latency within budget.

[Web page](https://roadmap-knowledge-flow.vercel.app/#roadmap-m4)

```mermaid
flowchart TB
  subgraph lane1["Bounded loop (A01)"]
    n_start["<b>Task + tools + limits</b><br/>harness config, least privilege"]
    n_limits["<b>Limits exceeded?</b><br/>turns · tokens · deadline"]
    n_call["<b>A01 · Call the model</b><br/>messages + tools<br/><i>Concept</i>"]
    n_decide["<b>Read stop_reason</b><br/>tool_use · end_turn · other"]
    n_run["<b>Validate → approve → run</b><br/>repeat guard, retries ≤2"]
    n_append["<b>Append tool_result</b><br/>next turn"]
  end
  subgraph lane2["Exits and stop reasons"]
    n_esc["<b>Escalate / partial</b><br/>max_tokens · refusal · loop"]
    n_gate["<b>Completion gate</b><br/>tests · schema · rubric"]
    n_done["<b>Done</b><br/>verified result"]
  end
  subgraph lane3["Controls around the loop"]
    n_a04["<b>A04 · Runtime + tool belt</b><br/>model, prompt, tools, controller<br/><i>Concept</i>"]
    n_a02["<b>A02 · Planning + state</b><br/>persist plan outside context<br/><i>Concept</i>"]
    n_a05["<b>A05 · Context + memory</b><br/>smallest high-signal tokens<br/><i>Concept</i>"]
    n_a06["<b>A06 · Guardrails + HITL</b><br/>hooks, permissions, approvals<br/><i>Concept</i>"]
    n_a07["<b>A07 · Subagents</b><br/>isolated context, summary back<br/><i>Concept</i>"]
    n_a08["<b>A08 · Observability</b><br/>traces + failure taxonomy<br/><i>Concept</i>"]
  end
  subgraph lane4["Prove it"]
    n_a03["<b>A03 · Agent evaluation</b><br/>pass@k · pass^k · graders<br/><i>Concept</i>"]
  end
  n_start --> n_limits
  n_limits --> n_call
  n_done -.->|"evaluate"| n_a03
  n_a04 -.-> n_a02
  n_a02 -.-> n_a05
  n_a05 -.-> n_a06
  n_a06 -.-> n_a07
  n_a07 -.-> n_a08
  n_call --> n_decide
  n_decide ==>|"end_turn"| n_gate
  n_gate ==>|"gate ok"| n_done
  n_decide -->|"tool_use"| n_run
  n_run --> n_append
  n_append -.->|"next turn"| n_limits
  n_decide -.->|"max_tokens / refusal"| n_esc
  n_gate -.->|"gate fails: feed back"| n_call
```

#### Expected outcome

- Bounded autonomous execution.

#### A01 · Agent loop

- **Concept:** Autonomous tool use
- **Definition:** An agent dynamically chooses next actions.
- **Apply when:** Open-ended troubleshooting.
- **How it works:** The agent observes state, calls tools, evaluates results and stops at success or safety limits.
- **Case study:** Debug CI failure.
- **Best practice:** Use bounded steps and clear termination.
- **Core knowledge:** Loop mechanics: send messages + tools → if stop_reason == tool_use, execute and append tool_result → repeat until end_turn or a limit; handle max_tokens, pause_turn, refusal explicitly; gather context → act → verify.

#### A02 · Planning and state

- **Concept:** Context management
- **Definition:** State preserves goals and observations across steps.
- **Apply when:** Long-running tasks.
- **How it works:** Compact plans and checkpoints support continuity and recovery.
- **Case study:** Multi-file refactor.
- **Best practice:** Keep state relevant and traceable.
- **Core knowledge:** Context window as a finite budget; compaction / summarisation; clearing stale tool results; structured notes (progress file, TODO list); just-in-time retrieval via paths and IDs; git commits as checkpoints.

#### A03 · Agent evaluation

- **Concept:** Outcome quality
- **Definition:** Task success and safety are evaluated separately.
- **Apply when:** Before deployment.
- **How it works:** Representative tasks test outcomes and failures; human gates intercept high-impact actions.
- **Case study:** Agent prepares but does not merge PR.
- **Best practice:** Measure outcomes, latency and failures.
- **Core knowledge:** Task, trial, grader, transcript, outcome; grader types: code-based, model-based, human; capability vs regression evaluations; pass@k (succeeds at least once in k) vs pass^k (succeeds every time in k); reading transcripts.

#### A04 · Agent runtime and tool belt

- **Concept:** Components of an agent harness
- **Definition:** An agent = model + system prompt + tools + loop controller + permissions + state. A harness (e.g. Claude Agent SDK, Claude Code) supplies the loop, built-in tools and controls.
- **Apply when:** Choosing between building a raw tool-use loop and adopting an agent framework.
- **How it works:** Typical built-in tools: file read / write / edit, search (glob, grep), shell, web search / fetch, task list, subagent delegation, plus MCP tools. The controller runs tools (in parallel where independent), appends results and enforces limits; permission modes decide whether calls run automatically, need approval, or are planning-only.
- **Case study:** CI-failure agent with read-only repo access, a shell restricted to the test runner, and a Jira MCP tool for comments.
- **Best practice:** Give the smallest tool set that solves the task; read-only by default; separate planning mode from execution mode for risky work.

#### A05 · Context engineering and memory

- **Concept:** Managing the agent’s working memory
- **Definition:** Curating the smallest high-signal set of tokens for each step: what to load, when, and what to drop.
- **Apply when:** Long-horizon tasks, large codebases, multi-hour runs.
- **How it works:** Just-in-time retrieval (keep paths and IDs, load content when needed); compaction summarises history near the limit; tool-result clearing removes stale outputs; structured note-taking (NOTES.md, TODO list, progress file) persists state; long-term memory stores durable facts outside the window; subagents return condensed summaries.
- **Case study:** Multi-day migration: the agent keeps progress.md + git commits, so a new session resumes at step 14 without re-reading the codebase.
- **Best practice:** Measure context per turn; put durable decisions in files; restate goal after compaction; never rely on the model “remembering” earlier turns verbatim.

#### A06 · Guardrails: hooks, permissions and human-in-the-loop

- **Concept:** Deterministic control around a probabilistic loop
- **Definition:** Guardrails are code-enforced checks that run regardless of what the model decides.
- **Apply when:** Any agent that writes, deletes, deploys, spends money or contacts people.
- **How it works:** Permission rules (allow / ask / deny) gate tools. Lifecycle hooks run your code at events such as PreToolUse, PostToolUse, UserPromptSubmit, Stop, SubagentStop, PreCompact, SessionStart . A PreToolUse hook can deny, ask, allow or modify a call; when hooks disagree, deny wins over ask, which wins over allow. Sandboxing limits file-system and network reach.
- **Case study:** PreToolUse hook blocks rm -rf and any kubectl delete outside the QA namespace; Stop hook refuses completion until tests pass.
- **Best practice:** Put must-always rules in hooks or permissions; keep prompts for judgement. Require human approval for irreversible or external side effects. Verify hooks also apply to subagents in your client version.

#### A07 · Subagents

- **Concept:** Delegated agents with isolated context
- **Definition:** A subagent is a separately configured agent (own system prompt, tool set, optionally own model) invoked by a main agent for a bounded task; it returns a summary, not its full transcript.
- **Apply when:** Context-heavy side tasks (search, log analysis, code review), specialised roles, or parallel independent work.
- **How it works:** Main agent delegates with a brief → subagent works in a fresh context with only its allowed tools → returns a condensed result. In Claude Code, subagents are defined as Markdown files with frontmatter (name, description, tools, model) in .claude/agents/ or \~/.claude/agents/ .
- **Case study:** A log-investigator subagent reads 200 MB of Splunk exports and returns a 30-line root-cause summary to the main agent.
- **Best practice:** Give each subagent a narrow description, minimal tools and an explicit output format; keep delegation depth shallow; parallelise only independent subtasks.

#### A08 · Agent observability and failure modes

- **Concept:** Seeing and classifying what went wrong
- **Definition:** Structured traces of every model call, tool call, decision and limit hit, plus a taxonomy of agent failures.
- **Apply when:** Debugging, evaluation, incident review, production monitoring.
- **How it works:** Each run gets a trace ID; spans record prompt version, model ID, tool name and arguments, result size, latency, tokens, stop reason. Failures are tagged: loop / no progress, hallucinated tool or argument, fabricated fact, wrong tool, premature completion, permission denial, budget exhaustion, injection attempt.
- **Case study:** Dashboard shows 12% of runs hit max turns; traces reveal the agent repeatedly re-reading the same file — fixed by a better tool response.
- **Best practice:** Read transcripts weekly; turn every failure class into an evaluation case; alert on loop and budget signals.

#### Agent deep dive · anatomy

- **Model — reasoning, tool selection** — required — pinned model ID; thinking budget
- **System prompt** — role, goals, rules, output contract — required — versioned with evals
- **Tools (built-in, custom, MCP)** — act and fetch context — required — schemas, validation, least privilege
- **Loop controller** — runs tools, appends results, enforces limits — required — max turns, budgets, timeout, stop-reason handling
- **Permissions + hooks** — allow/ask/deny, deterministic checks — required for write actions — policy files, PreToolUse / Stop hooks
- **State + memory** — plan, progress, durable facts — required for long tasks — files, stores, compaction
- **Skills — on-demand procedures — optional** — trigger tests
- **Subagents — isolated delegated work** — optional — depth / fan-out caps
- **Observability — traces, metrics, replay** — required in production — trace IDs, dashboards
- **Human-in-the-loop** — approvals, escalation — required for irreversible actions — approval UI, timeouts

#### Agent deep dive · stop-reason handling (Claude Messages API)

- **tool_use** — model requests tool calls → validate args → execute (parallel if independent) → append tool_result → next turn
- **end_turn** — model believes it is done → run completion gate (tests / rubric); if failing, feed result back within limits
- **max_tokens** — output truncated → do not treat as success; continue or raise limit; never parse partial JSON as complete
- **pause_turn** — long server-side tool turn paused → send the response back to continue
- **refusal** — model declined → stop, log, escalate to human; do not auto-retry with rephrasing
- **stop_sequence** — custom stop hit → handle per design

#### Agent deep dive · bounded loop defaults

- MAX_TURNS=25; MAX_TOOL_RETRIES=2; REPEAT_LIMIT=3; BUDGET_TOKENS=…; DEADLINE=now()+15min
- Transient API errors: backoff + jitter, max 3
- Tool calls: schema check, repeat counter by hash(name, args), approval, retry with idempotency key
- Numbers are training defaults to start from; tune them with evaluation data for each system

#### Evaluation gateway · Agent

- **Gate criteria (exit to next module):** pass^k at the agreed level on capability tasks; regression suite green; zero unapproved irreversible actions; cost and latency within budget.
- **Infinite-loop guard:** Hard caps in code: max turns, token / cost budget, wall-clock timeout; no-progress detector (same tool + same args ≥3 times, or unchanged state for N turns); oscillation detector (A→B→A); exit returns partial result with explicit status.
- **Hallucination guard:** Completion gate verifies claims with tests or tool evidence; agent must cite file paths, command output or sources for factual claims; hallucinated tools / args counted in traces; “I could not verify” is an allowed outcome.
- **Max-retries policy:** Separate layers: API-level retries (transient, max 3, backoff + jitter), tool-level retries (max 2, idempotent only), task-level re-attempts (max 1 with changed plan). Never stack retries across layers.
- **Senior AI architect key point:** Start with the simplest loop; add autonomy only where it measurably helps. Control flow, limits and safety live in the harness; the model only proposes.

#### Module outcome checklist · Agent

- [ ] Implements a bounded agent loop that handles every stop reason (A01).
- [ ] Persists plan and progress so a fresh context can resume (A02, A05).
- [ ] Evaluates with multiple trials (pass@k / pass^k) and deterministic graders (A03).
- [ ] Configures the tool belt and permission mode with least privilege (A04).
- [ ] Enforces must-always rules with hooks / permissions and a completion gate (A06).
- [ ] Uses a subagent to isolate a context-heavy subtask and verifies its output (A07).
- [ ] Produces traces and a failure taxonomy from real runs (A08).

#### Diagram notes

- **Task + tools + limits** — Define the objective, the smallest tool set, permission mode and limits (max turns, token budget, deadline). Reference defaults: MAX_TURNS 25, MAX_TOOL_RETRIES 2, REPEAT_LIMIT 3, deadline 15 min.
- **Limits exceeded?** — Checked every turn in code: if now > DEADLINE or tokens_used > BUDGET → return a partial result with status budget_exhausted. After MAX_TURNS return partial max_turns_reached — an explicit status, never silent.
- **Read stop_reason** — Handle every stop reason explicitly: tool_use (run tools), end_turn (completion gate), max_tokens and refusal (escalate), pause_turn (send the response back to continue), stop_sequence (handle per design). An unhandled one is a silent failure.
- **Validate → approve → run** — For each tool call: reject invalid schema (hallucinated tool or args), hash name+args and stop on more than 3 repeats (no_progress_loop), ask a human where required, then run with bounded retries (idempotency key, transient errors only) and append a truncated result.
- **Append tool_result** — Results are appended to the messages; the loop returns to the limits check. Context management (A02/A05) keeps only what is needed.
- **Escalate / partial** — max_tokens: never treat truncation as success or parse partial JSON. refusal: stop, log, escalate to a human, do not auto-retry with rephrasing. no_progress_loop and budget exhaustion return a partial result with explicit status.
- **Completion gate** — On end_turn run a deterministic completion check first (tests, schema, rubric). If it fails, feed the result back (counts against MAX_TURNS); if it passes, return done.
- **Done** — Success is verified by evidence, not by the model saying it is done. “I could not verify” is an allowed outcome.

### 5 · Multi-agent — concurrent agents, isolated responsibilities

> **Expected outcome:** Concurrent agents with isolated responsibilities. **Checkpoints:** M01 Agent multiplexing; M02 Delegation contracts; M03 Result reconciliation. **Exit gate:** Integrated result passes shared tests; quality gain over single-agent baseline justifies the measured token and review cost.

[Web page](https://roadmap-knowledge-flow.vercel.app/#roadmap-m5)

```mermaid
flowchart LR
  subgraph lane1["Human coordinator"]
    n_split["<b>Split into independent tasks</b><br/>only parallelise what is separable"]
    n_brief["<b>M02 · Delegation brief</b><br/>objective, scope, tools, output, budget<br/><i>Concept</i>"]
  end
  subgraph lane2["Worker session 1"]
    n_a["<b>M01 · Session A (worktree)</b><br/>own context, own files<br/><i>Concept</i>"]
  end
  subgraph lane3["Worker session 2"]
    n_b["<b>Session B (worktree)</b><br/>e.g. docs or API review"]
  end
  subgraph lane4["Worker session 3"]
    n_c["<b>Session C (worktree)</b><br/>e.g. tests or security review"]
  end
  subgraph lane5["Integration owner"]
    n_recon["<b>M03 · Reconcile results</b><br/>detect conflicts, name an owner<br/><i>Concept</i>"]
    n_tests["<b>Shared tests pass?</b><br/>regression after reconciliation"]
    n_gate["<b>Evaluation gateway</b><br/>beats single-agent baseline"]
  end
  n_split --> n_brief
  n_brief --> n_a
  n_brief --> n_b
  n_brief --> n_c
  n_a --> n_recon
  n_b --> n_recon
  n_c --> n_recon
  n_recon --> n_tests
  n_tests ==>|"pass"| n_gate
  n_tests -.->|"fail: refine brief once"| n_brief
```

#### Expected outcome

- Concurrent agents with isolated responsibilities.

#### M01 · Agent multiplexing

- **Concept:** Parallel agent sessions
- **Definition:** Several independent agents work concurrently.
- **Apply when:** Separable sprint tasks.
- **How it works:** Two to four sessions work in isolated contexts while progress is coordinated.
- **Case study:** Tests, docs and API review in parallel.
- **Best practice:** Avoid overlapping edits.
- **Core knowledge:** Separate context windows per session; git worktrees or branches per session; the human as coordinator; agreed merge cadence and definition of done.

#### M02 · Delegation contracts

- **Concept:** Worker task decomposition
- **Definition:** Each worker has bounded scope and output expectations.
- **Apply when:** Parallel research and coding.
- **How it works:** A parent assigns tasks; workers return outputs checked against contracts.
- **Case study:** Separate security and performance reviews.
- **Best practice:** Define acceptance and provenance.
- **Core knowledge:** Delegation brief = objective, scope and out-of-scope, inputs, allowed tools, output format, effort budget, stop condition; workers return a condensed result, not their full transcript.

#### M03 · Result reconciliation

- **Concept:** Conflict management
- **Definition:** Parallel outputs may disagree or collide.
- **Apply when:** Shared repository work.
- **How it works:** An integrator compares changes, resolves conflicts and runs common validation.
- **Case study:** Two incompatible API proposals.
- **Best practice:** Assign one integration owner.
- **Core knowledge:** Conflict types: textual merge, semantic (both build, behaviour conflicts), factual disagreement; resolution by tests, evidence quality, or a named human decision.

#### Evaluation gateway · Multi-agent

- **Gate criteria (exit to next module):** Integrated result passes shared tests; quality gain over single-agent baseline justifies the measured token and review cost.
- **Infinite-loop guard:** Fan-out cap and delegation depth cap (e.g. depth 1–2) enforced in code; workers cannot re-delegate back to the parent; per-worker turn and time limits.
- **Hallucination guard:** Workers return evidence with findings; the integrator rejects claims without evidence; contradictions are surfaced, not merged away.
- **Max-retries policy:** A failed worker is retried at most once with a refined brief, then reassigned or escalated; retries must not duplicate side effects (idempotency keys, branch isolation).
- **Senior AI architect key point:** Parallelism multiplies cost and review load. Use it only for independent work, and keep one accountable integration owner.

#### Module outcome checklist · Multi-agent

- [ ] Runs 2–4 isolated parallel sessions without file collisions (M01).
- [ ] Writes delegation briefs with scope, tools, output contract and budget (M02).
- [ ] Reconciles conflicting outputs with evidence and logs decisions (M03).
- [ ] Shows the quality gain versus a single-agent baseline and the extra token cost.

#### Diagram notes

- **Split into independent tasks** — Parallelize only tasks that can proceed independently. Do not parallelise tightly coupled tasks. Size human review capacity first: parallel sessions multiply review load.
- **Session B (worktree)** — Another isolated session with its own context window and its own git worktree or branch. Two to four sessions in parallel; no two sessions edit the same files.
- **Session C (worktree)** — A third isolated session. Each worker returns a condensed result with evidence (sources, file paths, test output), not its full transcript. A failed worker is retried at most once with a refined brief.
- **Shared tests pass?** — Re-run shared tests after reconciliation. Resolve factual conflicts by evidence and source quality, not by which worker sounded most confident, and log every reconciliation decision with its reason.

### 6 · Orchestrator — controlled coordination and synthesis

> **Expected outcome:** Controlled coordination and synthesis. **Checkpoints:** O01 Routing and worker orchestration; O02 Retries and budgets; O03 Evaluator and aggregation. **Exit gate:** Orchestrated system beats the simpler alternative on the evaluation set within budget; failure-injection test shows correct fallback / escalation.

[Web page](https://roadmap-knowledge-flow.vercel.app/#roadmap-m6)

```mermaid
flowchart TB
  subgraph lane1["Coordinator"]
    n_req["<b>Variable, complex request</b><br/>subtasks not known in advance"]
    n_route["<b>O01 · Plan, route, delegate</b><br/>lead plans, workers execute<br/><i>Concept</i>"]
    n_agg["<b>Aggregate + synthesise</b><br/>only claims from worker outputs"]
  end
  subgraph lane2["Worker A"]
    n_wa["<b>Worker A</b><br/>own context + brief"]
  end
  subgraph lane3["Worker B"]
    n_wb["<b>Worker B</b><br/>own context + brief"]
  end
  subgraph lane4["Evaluate"]
    n_evalr["<b>O03 · Evaluator</b><br/>rubric · independent · bounded<br/><i>Concept</i>"]
    n_gate["<b>Evaluation gateway</b><br/>beats simpler alternative"]
  end
  subgraph lane5["Budgets + failure handling"]
    n_o02["<b>O02 · Retries + budgets</b><br/>one retry owner per call path<br/><i>Concept</i>"]
    n_partial["<b>Best partial + status</b><br/>never silent truncation"]
  end
  n_req --> n_route
  n_route --> n_wa
  n_route --> n_wb
  n_wa --> n_agg
  n_wb --> n_agg
  n_agg --> n_evalr
  n_evalr ==>|"threshold met"| n_gate
  n_evalr -.->|"revise: max 3 rounds"| n_route
  n_o02 -.->|"limits"| n_wb
  n_o02 -.->|"budget out"| n_partial
```

#### Expected outcome

- Controlled coordination and synthesis.

#### O01 · Routing and worker orchestration

- **Concept:** Coordination patterns
- **Definition:** Routing follows known paths; orchestrators delegate dynamic subtasks.
- **Apply when:** Complex variable tasks.
- **How it works:** A coordinator chooses workers, distributes work and synthesizes results.
- **Case study:** Incident triage across subsystems.
- **Best practice:** Start with simple routing.
- **Core knowledge:** Pattern taxonomy (Anthropic, Building Effective Agents): prompt chaining, routing, parallelisation (sectioning / voting), orchestrator-workers, evaluator-optimizer, autonomous agent. Orchestrator-workers: a lead plans, delegates to workers with their own context, then synthesises.

#### O02 · Retries and budgets

- **Concept:** Operational bounds
- **Definition:** Work must stop or recover safely.
- **Apply when:** Unreliable tools or costly runs.
- **How it works:** Timeout, retry and concurrency limits trigger fallbacks or escalation.
- **Case study:** Timed-out scanning worker.
- **Best practice:** Use bounded idempotent retries.
- **Core knowledge:** Error taxonomy: transient (429, 529 overloaded, 5xx, timeout) vs permanent (400 validation, 401/403, 404); exponential backoff with jitter; honour retry-after; idempotency keys; circuit breaker (closed / open / half-open); budget dimensions: tokens, cost, time, steps, fan-out.

#### O03 · Evaluator and aggregation

- **Concept:** Output synthesis
- **Definition:** Worker results are combined and checked.
- **Apply when:** Multi-perspective review.
- **How it works:** An aggregator combines results; evaluator feedback triggers limited revisions.
- **Case study:** Consolidated release recommendation.
- **Best practice:** Ground quality checks in tests.
- **Core knowledge:** Evaluator-optimizer loop; weighted rubric; acceptance threshold; independent evaluator (different prompt, context or model); keep the best-so-far candidate.

#### Evaluation gateway · Orchestrator

- **Gate criteria (exit to next module):** Orchestrated system beats the simpler alternative on the evaluation set within budget; failure-injection test shows correct fallback / escalation.
- **Infinite-loop guard:** Global budget shared across all workers; evaluator-optimizer limited to max rounds (e.g. 3) and stops on no improvement; orchestrator cannot spawn itself; circuit breaker opens on repeated worker failure.
- **Hallucination guard:** Synthesis step only uses claims present in worker outputs (traceable to worker + evidence); independent evaluator checks factual consistency; low-confidence results are labelled, not upgraded.
- **Max-retries policy:** Retry ownership defined per call path; retry budget per run (e.g. ≤10–20% extra calls); non-idempotent operations require idempotency keys or are not retried; exhausted budget returns best-so-far with status.
- **Senior AI architect key point:** An orchestrator is a distributed system: design for partial failure, back-pressure and observability first, cleverness second.

#### Module outcome checklist · Orchestrator

- [ ] Chooses routing vs orchestrator-workers with a written justification (O01).
- [ ] Configures time, step, token, cost and concurrency budgets with fallbacks (O02).
- [ ] Implements a rubric-based evaluator with a bounded revision loop (O03).
- [ ] Demonstrates graceful degradation when a worker fails.

#### Diagram notes

- **Variable, complex request** — Use an orchestrator when subtasks are variable. For known categories use simple routing; for a fixed pipeline use a workflow. Encode effort scaling: simple request → one worker, complex request → several with a hard cap.
- **Aggregate + synthesise** — The synthesis step uses only claims present in worker outputs, traceable to a worker and its evidence. Low-confidence results are labelled, not upgraded.
- **Worker A** — Workers execute bounded subtasks with their own context, a delegation brief, per-worker turn and time limits, and cannot re-delegate back to the parent.
- **Worker B** — A second worker. Failed workers are retried at most once with a refined brief, then reassigned or escalated; retries must not duplicate side effects.
- **Best partial + status** — When a budget runs out (tokens, cost, time, steps, fan-out) return the best partial result with an explicit status. A circuit breaker opens on repeated worker failure; retry budget per run is ≈10–20% extra calls.

### 7 · Workflow — production-oriented GenAI workflows

> **Expected outcome:** Production-oriented GenAI workflows. **Checkpoints:** W01 Prompt chaining and routing; W02 Parallel and evaluator workflows; W03 Shipped GenAI solution. **Exit gate:** Production readiness review passed: evaluation suite, SLOs (latency, cost per task), monitoring, runbook, kill switch, pinned model versions, security review.

[Web page](https://roadmap-knowledge-flow.vercel.app/#roadmap-m7)

```mermaid
flowchart TB
  subgraph lane1["Chain and route"]
    n_in["<b>Input</b><br/>known, repeatable process"]
    n_stage["<b>W01 · Stage + gate check</b><br/>validate before passing on<br/><i>Concept</i>"]
    n_router["<b>Router</b><br/>classifier + confidence threshold"]
    n_esc["<b>Escalate / safe default</b><br/>unknown or low confidence"]
  end
  subgraph lane2["Parallel and evaluate"]
    n_fan["<b>W02 · Fan-out</b><br/>sectioning or voting<br/><i>Concept</i>"]
    n_fanin["<b>Fan-in + evaluator</b><br/>merge · rank · vote · judge"]
  end
  subgraph lane3["Ship it"]
    n_ship["<b>W03 · Shipped GenAI solution</b><br/>kill switch, rollback, monitoring<br/><i>Concept</i>"]
  end
  n_in --> n_stage
  n_stage --> n_router
  n_router -->|"known category"| n_fan
  n_fan --> n_fanin
  n_fanin ==>|"readiness review"| n_ship
  n_router -.->|"unknown / low confidence"| n_esc
  n_stage -.->|"invalid output: fail fast"| n_esc
```

#### Expected outcome

- Production-oriented GenAI workflows.
- Note: the module checklist also lists W04 (operate on the approved stack with secrets, tracing and cost reporting); its checkpoint text is not in this file.

#### W01 · Prompt chaining and routing

- **Concept:** Predetermined execution
- **Definition:** A workflow follows explicit stages.
- **Apply when:** Repeatable business processes.
- **How it works:** Validated outputs flow between predefined stages; conditions route errors.
- **Case study:** Ticket classification to tests.
- **Best practice:** Fail fast on invalid intermediate output.
- **Core knowledge:** Programmatic gate checks between steps; a routing classifier with a confidence threshold and fallback route; prompt caching for repeated prefixes.

#### W02 · Parallel and evaluator workflows

- **Concept:** Compositional patterns
- **Definition:** Independent branches and feedback improve coverage.
- **Apply when:** Parallel analysis and refinement.
- **How it works:** Branches run independently then combine; an evaluator checks outputs against a rubric.
- **Case study:** Parallel test and security review.
- **Best practice:** Track cost and cap iterations.
- **Core knowledge:** Sectioning (different subtasks in parallel) vs voting (the same task sampled several times); fan-in strategies: merge, rank, vote, judge.

#### W03 · Shipped GenAI solution

- **Concept:** End-to-end delivery
- **Definition:** A deployed solution addresses a real user need.
- **Apply when:** L3a specialist demonstration.
- **How it works:** Input, model, tools, validation, deployment and monitoring form one usable system.
- **Case study:** Release-notes assistant.
- **Best practice:** Document ownership and operational controls.
- **Core knowledge:** Non-functional requirements: latency, cost per task, availability, data residency; observability (prompts, tool calls, token usage, outcomes); rollback; model version pinning; user feedback loop.

#### Evaluation gateway · Workflow

- **Gate criteria (exit to next module):** Production readiness review passed: evaluation suite, SLOs (latency, cost per task), monitoring, runbook, kill switch, pinned model versions, security review.
- **Infinite-loop guard:** Workflow graph is acyclic or every cycle has an explicit counter; end-to-end timeout per run; dead-letter queue for items that exceed limits.
- **Hallucination guard:** Each stage validates its input and output; grounded stages require citations; monitoring samples outputs for human review; drift alerts on quality metrics.
- **Max-retries policy:** Per-stage retry policy (transient only, max 3, backoff + jitter); poison messages go to a dead-letter queue after the limit; whole-run replays are manual and idempotent.
- **Senior AI architect key point:** Prefer predictable workflows over agents where the path is known; reliability, cost and operability are product features.

#### Module outcome checklist · Workflow

- [ ] Builds a chained / routed workflow with gate checks and an escalate route (W01).
- [ ] Builds a parallel or evaluator workflow and measures quality vs cost (W02).
- [ ] Ships an end-to-end GenAI solution with tests, owner, kill switch and rollback (W03).
- [ ] Operates it on the approved stack with secrets, tracing and cost reporting (W04).

#### Diagram notes

- **Input** — Choose a workflow when the process is predictable. Workflows follow predefined code paths; each stage has an input/output contract.
- **Router** — A routing classifier with a confidence threshold and a fallback route. Every router needs an “unknown / escalate” route; low-confidence classifications go to a human or a safe default, not a guess.
- **Escalate / safe default** — Default route for unknown or low-confidence classifications: a human queue or a safe default, never a guess. Fail fast on invalid intermediate output.
- **Fan-in + evaluator** — Fan-in must reconcile outputs, not just concatenate them; strategies are merge, rank, vote or judge. An evaluator checks outputs against a rubric with a stop rule. Give each branch its own timeout so one slow branch cannot block fan-in.

---

## Infrastructure

### 8 · Harness — the runtime that turns a model into a skill or agent

> **Expected outcome:** Understand, configure and test the runtime that turns a model into a working skill or agent. **Checkpoints:** H01 Agent harness basics; H02 Running skills inside a harness. The harness is the code around the model: loop controller, tool executor, context manager, skill loader, permissions and hooks, limits, state and memory, tracer. It is not a step in the chain but the runtime around every pattern.

[Web page](https://roadmap-knowledge-flow.vercel.app/#roadmap-m8)

```mermaid
flowchart TB
  subgraph lane1["H01 · Harness run loop"]
    n_build["<b>Context manager builds request</b><br/>system prompt, history, results"]
    n_model["<b>Model proposes</b><br/>text or tool calls<br/><i>Concept</i>"]
    n_perm["<b>Permissions + hooks</b><br/>allow · ask · deny"]
    n_exec["<b>Tool registry + executor</b><br/>validate, run, return real results"]
    n_trace["<b>Tracer logs the step</b><br/>one trace ID per run"]
    n_limits["<b>Limits reached?</b><br/>turns · time · tokens · repeats"]
  end
  subgraph lane2["H02 · A skill comes alive"]
    n_discover["<b>Startup: scan skill folders</b><br/>name + description into context"]
    n_match["<b>Model matches the task</b><br/>by description"]
    n_load["<b>Harness loads SKILL.md</b><br/>on activation<br/><i>Concept</i>"]
    n_use["<b>Reads files / runs scripts</b><br/>through the harness’s tools"]
  end
  n_build --> n_model
  n_model --> n_perm
  n_use -.->|"uses harness tools"| n_exec
  n_perm -->|"allowed"| n_exec
  n_exec --> n_trace
  n_trace --> n_limits
  n_limits -.->|"continue until end_turn"| n_build
  n_discover --> n_match
  n_match --> n_load
  n_load --> n_use
  n_discover -.->|"metadata in context"| n_build
```

#### Expected outcome

- Understand, configure and test the runtime that turns a model into a working skill or agent.

#### Harness basics

- A harness is the code around the model that turns a single model call into a working skill or agent
- The model decides what to do next; the harness decides how it runs: sends the prompt, offers tools, executes tool calls, feeds results back, loads skills and memory, checks permissions, enforces limits, records what happened
- Tester’s analogy: a test harness (driver + stubs + runner + reporter) around a system under test; the model is the brain, the harness the body and safety rails
- Ready-made: Claude Code, Claude Agent SDK; home-made: a 40-line Python loop around the Messages API
- Agent harness runs the agent in real work; evaluation harness runs it many times against a test set and scores results

#### The parts of an agent harness

- **Loop controller** — calls the model, reads stop_reason, decides whether to continue
- **Tool registry + executor** — lists tools, validates arguments, runs them, returns results
- **Context manager** — builds each request; trims or compacts when full
- **Skill loader** — shows skill names and descriptions; loads SKILL.md and files when chosen
- **Permissions + hooks** — allow, ask or deny each action; fixed checks before and after tools
- **Limits** — max turns, time, tokens, cost, repeated-call detection
- **State + memory** — saves plan, progress and facts outside the conversation
- **Tracer** — logs every model call, tool call, decision and limit hit

#### H01 · Agent harness basics

- **Concept:** The runtime around the model
- **Definition:** The harness is the program that calls the model in a loop, runs the tools it asks for, and controls context, permissions, limits and logging.
- **Apply when:** Any time a model must do more than answer one prompt: use tools, follow a skill, or work across several steps.
- **How it works:** Harness sends request → model replies with text or tool calls → harness validates and executes tools → appends real results → repeats until done or a limit is hit.
- **Case study:** Claude Code is a harness for coding work; a team’s Python loop around the Messages API with Jira and Splunk tools is a harness for bug triage.
- **Best practice:** Start with a ready-made harness (Claude Code, Claude Agent SDK) before writing your own; write your own only when you need control it cannot give.
- **Core knowledge:** The model only proposes actions; the harness executes them. Stop reasons (tool_use, end_turn, max_tokens, refusal) drive the loop. Limits and permissions live in harness code, not in the prompt.

#### H02 · Running skills inside a harness

- **Concept:** How a skill comes alive
- **Definition:** A skill is passive files; the harness discovers it, shows its description to the model, loads it on demand and provides the tools its instructions need.
- **Apply when:** Packaging team procedures (triage, test design, report writing) so any agent in the harness can use them.
- **How it works:** Startup: harness scans skill folders and adds each name + description to context. Match: model picks a skill for the task. Load: harness adds SKILL.md. Use: model reads extra files or runs scripts through the harness’s file and shell tools.
- **Case study:** A test-case-design skill works in Claude Code because the harness gives it file read and script execution; in a harness without a shell tool, its scripts cannot run.
- **Best practice:** Check that the harness provides every tool the skill relies on; keep skill permissions no wider than the harness policy.
- **Core knowledge:** Three loading levels: metadata always, SKILL.md on activation, other files on demand. A skill cannot do more than the harness’s tools and permissions allow.

#### Module outcome checklist · Harness

- [ ] **Concept:** names the concept of H01 (the runtime around the model) and H02 (how a skill comes alive in a harness).
- [ ] **Definition:** defines a harness and explains how it discovers, loads and runs a skill, in their own words.
- [ ] **Situation to apply:** identifies when a harness is needed and when a skill should be packaged to run inside one.
- [ ] **Case study:** walks through the H01 and H02 case studies and explains what the harness controls in each.

#### Diagram notes

- **Context manager builds request** — Builds each request from the system prompt, history and tool results; trims or compacts when full (drops old log dumps, keeps the plan). Skill names and descriptions are added at startup.
- **Permissions + hooks** — Allows, asks or denies each action and runs fixed checks before and after tools. Example: read = allow, update ticket = ask a human. Limits and permissions live in harness code, not in the prompt.
- **Tool registry + executor** — Lists available tools, validates arguments, runs them and returns results (for example jira_get_issue, splunk_search). If an action is not in the tool list, the agent cannot do it — the first safety boundary.
- **Tracer logs the step** — Logs every model call, tool call, decision and limit hit so every run can be replayed from the trace. State and memory (for example progress.md) persist plan and progress outside the conversation.
- **Limits reached?** — Max turns, time, tokens, cost and repeated-call detection, for example stop after 20 turns or 10 minutes. Otherwise the loop continues until end_turn.
- **Startup: scan skill folders** — The harness scans skill folders and adds each name and description to context. Loading all skill bodies at startup is an anti-pattern.
- **Model matches the task** — The model picks the best skill for the task by reasoning over the descriptions. If a skill misfires, check the harness log first: was it discovered, chosen, loaded?
- **Reads files / runs scripts** — The model reads extra files or runs scripts through the harness’s file and shell tools. A skill cannot do more than the harness’s tools and permissions allow; in a harness without a shell tool its scripts cannot run.

---

## Applies to all modules

### End-to-end architecture: how the nine layers connect

> Three categories: building blocks (Prompting, Skill, Tool/MCP, RAG), runtime patterns (Agent, Multi-agent, Orchestrator, Workflow) and infrastructure (Harness). They are combined per solution, not run as a nine-step pipeline.

[Web page](https://roadmap-knowledge-flow.vercel.app/#roadmap-x3)

```mermaid
flowchart TB
  subgraph lane1["Building blocks — what the model works with"]
    n_prompt["<b>Prompting</b><br/>intent, context, output contract<br/><i>Block</i>"]
    n_skill["<b>Skill</b><br/>reusable procedures<br/><i>Block</i>"]
    n_tool["<b>Tool Calling / MCP</b><br/>validated, authorised operations<br/><i>Block</i>"]
    n_rag["<b>RAG</b><br/>evidence with citations<br/><i>Block</i>"]
  end
  subgraph lane2["Runtime patterns — how work gets done"]
    n_agent["<b>Agent</b><br/>one loop, tools, stop<br/><i>Pattern</i>"]
    n_multi["<b>Multi-agent</b><br/>parallel isolated sessions<br/><i>Pattern</i>"]
    n_orch["<b>Orchestrator</b><br/>delegate → workers → synthesise<br/><i>Pattern</i>"]
    n_wf["<b>Workflow</b><br/>fixed stages, gates, approvals<br/><i>Pattern</i>"]
  end
  subgraph lane3["Infrastructure — the harness runs everything"]
    n_h1["<b>Loop controller</b><br/>stop_reason drives the loop<br/><i>Harness</i>"]
    n_h2["<b>Tool executor</b><br/>runs what the model proposes<br/><i>Harness</i>"]
    n_h3["<b>Context + skill loader</b><br/>builds each request<br/><i>Harness</i>"]
    n_h4["<b>Permissions + hooks + limits</b><br/>deterministic control<br/><i>Harness</i>"]
    n_h5["<b>State + tracer</b><br/>replayable runs<br/><i>Harness</i>"]
  end
  n_prompt --> n_skill
  n_skill --> n_tool
  n_h4 --> n_h5
  n_agent -.->|"runs inside"| n_h1
  n_tool -->|"used by"| n_agent
  n_agent --> n_multi
  n_multi --> n_orch
  n_orch --> n_wf
  n_rag -.->|"as a tool"| n_agent
  n_h1 --> n_h2
  n_h2 --> n_h3
  n_h3 --> n_h4
```

#### How the roadmap connects

- Nine layers; not a sequential pipeline where every request passes through all nine — building blocks, runtime patterns and cross-cutting infrastructure combined per solution
- Building blocks (Prompting · Skill · Tool/MCP · RAG): instructions, procedures, capabilities and evidence
- Runtime patterns (Agent · Multi-agent · Orchestrator · Workflow): loops, delegation, coordination and stages; start with the simplest that works
- Infrastructure (Harness): the runtime around every pattern

#### Architecture boundaries

- Harness wraps everything: every agent, orchestrator and workflow runs inside a harness; the model proposes, the harness executes, limits and records
- Skill vs tool: a skill is instructions loaded into context; a tool is an operation the harness executes
- Agent vs workflow: an agent dynamically chooses its next action; a workflow follows predefined control flow with gates
- Multi-agent vs orchestrator: workers execute subtasks in isolation; a coordinator plans, delegates, budgets and synthesises
- RAG vs system prompt: RAG retrieves evidence for external or changing knowledge; always-apply rules live in the system prompt, SKILL.md or harness code
- Start simple: single prompt → agent → multi-agent → orchestrator

#### Diagram notes

- **Prompting** — **Role:** define intent, context, constraints and output contract. **Actor:** task owner / prompt designer. **Handoff:** prompt version and response contract.
- **Skill** — **Role:** package reusable procedures with scripts and references. **Actor:** skill author / maintainer. **Handoff:** SKILL.md, scripts, references. A skill is instructions the harness loads into context; skills say what to do.
- **Tool Calling / MCP** — **Role:** expose validated, authorised operations on external systems. **Actor:** tool / MCP developer. **Handoff:** tool result or is_error. A tool is an operation the harness executes; tools do it.
- **RAG** — **Role:** retrieve relevant chunks from a knowledge source with citations. **Actor:** knowledge / retrieval engineer. **Handoff:** cited passages and retrieval evidence. Never put always-apply rules behind a search that can miss.
- **Agent** — **Role:** choose actions, use tools, follow skills and stop safely. **Actor:** agent engineer. **Handoff:** action trace and task result. Use an agent when the path is unknown.
- **Multi-agent** — **Role:** execute isolated parallel subtasks with independent contexts. **Actor:** worker agents / integration owner. **Handoff:** independent work products.
- **Orchestrator** — **Role:** plan, delegate to workers, budget, recover and synthesise. **Actor:** coordinator / orchestrator. **Handoff:** dispatch plan and aggregated result.
- **Workflow** — **Role:** run predefined business stages, gates and approvals. **Actor:** workflow owner / application engineer. **Handoff:** end-to-end business outcome. Use a workflow when the path is known.
- **Loop controller** — The harness is not a step in the chain; it is the runtime around every pattern. It calls the model, executes tools, loads skills, enforces limits and permissions, and records traces. Change the harness and the same model behaves differently.

### Choosing the right pattern

> Decision flow from “one clear answer from one prompt” up to orchestrator, plus RAG as a tool inside any pattern. Escalate only when evaluations prove the gain.

[Web page](https://roadmap-knowledge-flow.vercel.app/#roadmap-x2)

```mermaid
flowchart TB
  subgraph lane1["If the task…"]
    n_q1["<b>One prompt enough?</b><br/>one clear answer"]
    n_q2["<b>Tools, path known?</b><br/>predictable process"]
    n_q3["<b>Tools, path unknown?</b><br/>steps depend on results"]
    n_q4["<b>Parallel subtasks?</b><br/>independent, separable"]
    n_q5["<b>Plan + delegate?</b><br/>variable subtasks"]
    n_q6["<b>Private, changing data?</b><br/>needs evidence"]
  end
  subgraph lane2["Start with"]
    n_r1["<b>Prompting (single call)</b>"]
    n_r2["<b>Workflow (chain, route)</b>"]
    n_r3["<b>Agent (single loop)</b>"]
    n_r4["<b>Multi-agent</b>"]
    n_r5["<b>Orchestrator</b>"]
    n_r6["<b>RAG as a tool</b>"]
  end
  subgraph lane3["Escalate to"]
    n_e1["<b>Add a skill</b><br/>if the procedure is reusable"]
    n_e2["<b>Add gates, parallel stages</b><br/>as needed"]
    n_e3["<b>Multi-agent</b><br/>context overflow, independent"]
    n_e4["<b>Orchestrator</b><br/>workers need coordination"]
    n_e5["<b>Keep it, cap it</b><br/>depth, fan-out and budget"]
    n_e6["<b>Agentic RAG</b><br/>agent refines its query"]
  end
  n_q1 -->|"no"| n_q2
  n_q2 -->|"no"| n_q3
  n_q6 ==>|"yes"| n_r6
  n_r1 -.-> n_e1
  n_r2 -.-> n_e2
  n_r3 -.-> n_e3
  n_r4 -.-> n_e4
  n_r5 -.-> n_e5
  n_r6 -.-> n_e6
  n_q3 -->|"no"| n_q4
  n_q4 -->|"no"| n_q5
  n_q5 -->|"no"| n_q6
  n_q1 ==>|"yes"| n_r1
  n_q2 ==>|"yes"| n_r2
  n_q3 ==>|"yes"| n_r3
  n_q4 ==>|"yes"| n_r4
  n_q5 ==>|"yes"| n_r5
```

#### Architect principles

- Simplicity first: single call → workflow → agent → multi-agent; climb only when evaluations prove the gain
- Determinism around probability: the model proposes; code validates, limits, authorises and decides when to stop
- Evaluation-driven development: write evaluations before features; every production failure becomes a test
- Fail closed and visibly: on doubt, ask a human or return an explicit partial status — never a confident guess
- Defence in depth: prompts, schemas, permissions, hooks, sandbox and review each catch different failures
- Measure the trade-off: quality, cost, latency and risk are reported together for every design decision

#### Pattern taxonomy (Anthropic, Building Effective Agents)

- Prompt chaining, routing, parallelisation (sectioning / voting), orchestrator-workers, evaluator-optimizer, autonomous agent
- Agent vs workflow: an agent dynamically chooses its next action; a workflow follows predefined control flow with gates
- Multi-agent is the hands; the orchestrator is the manager

#### Diagram notes

- **One prompt enough?** — Start simplest: single prompt → agent → multi-agent → orchestrator. Add complexity only when evaluations prove the gain justifies the cost.

### Evaluation gateway standard & retry decisions

> Every module gateway enforces the same reliability controls in code, with evidence: infinite loops, hallucination, retries, budget and latency, safety and irreversible actions, observability. Includes the retry decision table.

[Web page](https://roadmap-knowledge-flow.vercel.app/#roadmap-x1)

```mermaid
flowchart LR
  subgraph lane1["Detect and classify"]
    n_err["<b>A call fails</b><br/>API, tool or model output"]
    n_cls["<b>Classify the error</b><br/>before any retry"]
  end
  subgraph lane2["Transient platform error"]
    n_trans["<b>429 · 529 · 5xx · timeout</b><br/>yes, bounded"]
    n_backoff["<b>Backoff + jitter</b><br/>honour retry-after"]
    n_fb["<b>Max 3 → fallback or escalate</b><br/>model, queue or human"]
  end
  subgraph lane3["Invalid model output"]
    n_inv["<b>Schema mismatch · bad JSON</b><br/>1–2 times, changed input"]
    n_rep["<b>Re-prompt with the error</b><br/>exact validation message"]
    n_fv["<b>Fail visibly</b><br/>explicit status"]
  end
  subgraph lane4["Tool business error"]
    n_bz["<b>Not found · conflict</b><br/>no blind retry"]
    n_re["<b>is_error + agent re-plans</b><br/>within turn limit"]
  end
  subgraph lane5["Permanent, security or side effect"]
    n_perm["<b>400 · 401 · 403 · refusal</b><br/>never retry"]
    n_hum["<b>Stop, log, escalate</b><br/>to a human"]
    n_idem["<b>Non-idempotent side effect</b><br/>only with idempotency key"]
  end
  n_err --> n_cls
  n_cls -->|"transient"| n_trans
  n_perm --> n_hum
  n_cls -.->|"side effect"| n_idem
  n_trans --> n_backoff
  n_backoff --> n_fb
  n_cls -.->|"bad output"| n_inv
  n_inv --> n_rep
  n_rep --> n_fv
  n_cls -.->|"tool error"| n_bz
  n_bz --> n_re
  n_cls -.->|"permanent"| n_perm
```

#### Evaluation gateway standard (applies to all modules)

- Every module gateway enforces the same reliability controls, in code, with evidence.

#### Infinite loops / runaway runs

- **Controls:** max turns; token and cost budget; wall-clock timeout; no-progress detection (identical call + args, or unchanged state); oscillation detection; delegation depth and fan-out caps; bounded evaluator rounds; explicit exit status
- **Defaults:** turns 20–50 by task class; identical call ≥3 → stop; evaluator ≤3 rounds; subagent depth 1–2; fan-out ≤3–5
- **Evidence:** config file, a trace that hits each limit and exits with status, alert rule

#### Hallucination

- **Controls:** grounding in tool results or sources; citation per claim; “unknown / not found” allowed; schema validation of outputs and tool arguments; deterministic verification (tests, compiler, linter, API lookup); independent evaluator; quote-then-answer for long documents
- **Defaults:** unanswerable cases ≥10% of evaluation set; 100% of tool calls schema-validated
- **Evidence:** groundedness and abstention scores, hallucinated-tool count, failed-verification log

#### Retries

- **Controls:** classify errors first; retry transient only; backoff with jitter and retry-after; idempotency keys; single retry owner per call path; run-level retry budget; circuit breaker; change the input on content retries
- **Defaults:** transient API 3; tool 2; output-validation re-prompt 1–2; task re-plan 1; retry budget ≤10–20% extra calls
- **Evidence:** retry policy table, failure-injection test, no duplicated side effects in logs

#### Budget and latency

- **Controls:** per-run and per-day caps for tokens and cost; prompt caching; model tiering (smaller model for routing / grading where evaluation allows)
- **Defaults:** team-defined SLOs
- **Evidence:** cost-per-task report against baseline

#### Safety and irreversible actions

- **Controls:** least-privilege tools; allow / ask / deny policy; pre-action hooks; human approval for irreversible or external effects; sandbox; injection tests; remove one leg of the lethal trifecta
- **Defaults:** all write / delete / deploy / send actions = ask or deny by default
- **Evidence:** approval log, denied-call log, injection test matrix

#### Observability

- **Controls:** trace ID per run; spans for model and tool calls with prompt version and model ID; failure taxonomy; replay
- **Defaults:** 100% of runs traced in non-production; sampled in production
- **Evidence:** trace sample, failure dashboard, one root-cause analysis

#### Retry decision table

- Transient platform (429, 529, 5xx, timeout) — yes, bounded — backoff + jitter, honour retry-after, then fallback model / queue / escalate
- Invalid model output (schema mismatch, missing field, truncated JSON) — 1–2 times, changed input — re-prompt with the exact validation error, then fail visibly
- Tool business error (not found, conflict, precondition failed) — no blind retry — return is_error with reason; let the agent re-plan within turn limit
- Permanent / security (400, 401, 403, policy denial, refusal) — never — stop, log, escalate to human
- Non-idempotent side effect (payment, deploy, message sent, record created) — only with idempotency key — check state before retrying; otherwise escalate

#### Diagram notes

- **A call fails** — Classify errors first. Own retries at exactly one layer per call path to avoid retry amplification; never stack retries across layers (API 3, tool 2, output re-prompt 1–2, task re-plan 1).
- **Classify the error** — Error classes: transient platform (429, 529, 5xx, timeout), invalid model output, tool business error (not found, conflict, precondition), permanent/security (400, 401, 403, policy denial, refusal), non-idempotent side effect (payment, deploy, message, record).
- **429 · 529 · 5xx · timeout** — Retry yes, bounded. Action: exponential backoff with jitter, honour retry-after, then fallback model / queue / escalate.
- **Backoff + jitter** — Exponential backoff with jitter; honour retry-after. Retry budget per run ≈10–20% extra calls; a circuit breaker (closed / open / half-open) stops retry storms.
- **Max 3 → fallback or escalate** — After 3 transient retries switch to a fallback model, queue the work, or escalate. When a budget runs out return the best partial result with an explicit status.
- **Schema mismatch · bad JSON** — Invalid model output: retry 1–2 times with changed input — re-prompt with the exact validation error, then fail visibly. Never resend an identical prompt expecting a different result.
- **Re-prompt with the error** — Add the validation error to the new prompt so the content actually changes.
- **Fail visibly** — After 1–2 attempts fail with an explicit status instead of looping or guessing.
- **Not found · conflict** — Return is_error with the reason; let the agent re-plan within its turn limit.
- **is_error + agent re-plans** — The agent receives the actionable error as an observation and changes its plan; no automatic retry of the same call.
- **400 · 401 · 403 · refusal** — Permanent / security errors: never retry. Stop, log, escalate to a human.
- **Stop, log, escalate** — Log the denial with its reason — it is an audit trail and evaluation data.
- **Non-idempotent side effect** — Payment, deploy, message sent, record created: retry only with an idempotency key; check state before retrying, otherwise escalate.
