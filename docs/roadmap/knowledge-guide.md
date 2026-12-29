# What to know to meet all 64 DoD items

Study and work guide for the **L3+ AI Training Program, Batch 1**, applied to Claude Duet Lite.
Sources: the AIM site (roadmap, DoD checklist) and the 66 pages of its roadmap library, read on 2026-12-23; the file
*L2c → L3a Technical Roadmap v1.1* (33 checkpoints), read on 2026-12-24.
The content is rewritten and shortened. All tickets (CDL-7 to CDL-43) are in the [backlog](../backlog.md); see Jira for status and dates.

**Deadlines**

| Due | What to hand in |
|---|---|
| Thu 24/12 | One-page project proposal on the shared Drive, repository with a problem statement in the README, both links in AIM |
| Fri 25/12, before class | Slides in 3 parts: Concept, Tip & trick, Repo/Use case; at most 5 slides each, covering P01–P03 |
| Fri 25/12, online session | 3-minute pitch; present one part of G1 for 12 minutes |
| Sat 26/12, 22:00 | Prompt v1 applied to the project, 5 sample outputs, validator log |
| Fri 15/01 | Live demo and 1:1 interview |

**Contents**

- [Scoring](#scoring)
- [G1 Prompting](#g1-prompting-10-items): [P01](#p01---instruction-and-context-design) · [P02](#p02---few-shot-examples) · [P03](#p03---prompt-robustness)
- [G2 Skill](#g2-skill-6-items): [S01](#s01---agent-skill-anatomy) · [S03](#s03---skill-testing-and-safety) · [S04](#s04---description-and-trigger-engineering) · [S05](#s05---skill-runtime-tools-scripts-and-permissions) · [S06](#s06---skill-instructions-workflows-checklists-and-feedback-loops) · [S07](#s07---skill-distribution-and-lifecycle) · [Skill deep dive](#skill-deep-dive-components-rules-and-ecosystem)
- [G3 Tool Calling and MCP](#g3-tool-calling-and-mcp-7-items): [T01](#t01---tool-schemas) · [T02](#t02---mcp-architecture) · [T03](#t03---mcp-permissions)
- [G4 Agent](#g4-agent-14-items): [A01](#a01---agent-loop) · [A02](#a02---planning-and-state) · [A03](#a03---agent-evaluation) · [A04](#a04---agent-runtime-and-tool-belt) · [A05](#a05---context-engineering-and-memory) · [A06](#a06---guardrails-hooks-permissions-and-human-in-the-loop) · [A07](#a07---subagents) · [A08](#a08---agent-observability-and-failure-modes) · [Agent deep dive](#agent-deep-dive-stop-reasons-and-the-bounded-loop)
- [G5 Multi-agent](#g5-multi-agent-6-items): [M01](#m01---agent-multiplexing) · [M02](#m02---delegation-contracts) · [M03](#m03---result-reconciliation)
- [G6 Orchestrator](#g6-orchestrator-6-items): [O01](#o01---routing-and-worker-orchestration) · [O02](#o02---retries-and-budgets) · [O03](#o03---evaluator-and-aggregation)
- [G7 Workflow](#g7-workflow-4-items): [W01](#w01---prompt-chaining-and-routing) · [W02](#w02---parallel-and-evaluator-workflows) · [W03](#w03---shipped-genai-solution)
- [G8 Harness](#g8-harness-5-items): [Harness basics](#harness-basics) · [H01](#h01---agent-harness-basics) · [H02](#h02---running-skills-inside-a-harness) · [DoD items shared by H01 and H02](#dod-items-shared-by-h01-and-h02)
- [G9 RAG](#g9-rag-6-items): [RAG basics](#rag-basics) · [R01](#r01---retrieval-pipeline) · [R02](#r02---groundedness-evaluation) · [DoD items shared by R01 and R02](#dod-items-shared-by-r01-and-r02)
- [Principles shared by every module](#principles-shared-by-every-module) · [Architecture map](#architecture-map) · [Mock Project and Demo](#mock-project-and-demo) · [Work order](#work-order) · [Open questions for the mentor](#open-questions-for-the-mentor)

---

## Scoring

- The DoD has **64 items, all required**. You rate each one Met, Partly or Not met, with a link to the evidence.
- A module with **one item Not met scores at most 69**. Missing one small item costs more than leaving a big one unpolished.
- An item counts only when **both you and the mentor** confirm it.
- The site **does not publish** how points from 70 to 100 are given, or how much "Partly" costs. Meeting all 64 items is
  necessary, but this guide cannot promise a score of 100.

| Module | Items | Exam day | Module | Items | Exam day |
|---|---:|---|---|---:|---|
| G1 Prompting | 10 | D1 | G6 Orchestrator | 6 | D12 |
| G2 Skill | 6 | D3 | G7 Workflow | 4 | D15 |
| G3 Tool & MCP | 7 | D5 | G8 Harness | 5 | D13 |
| G4 Agent | 14 | D8 | G9 RAG | 6 | D13 |
| G5 Multi-agent | 6 | D10 | | | |

**From the DoD page to this guide:** the numbers are the same, so item 3 of Prompting on the page is **G1.3** here. The
requirements are shortened but keep the page's key terms, so you can find them with Ctrl+F.

**Layout.** Each module follows the checkpoints of the technical roadmap (P01, P02, …). DoD items that carry no checkpoint code
are placed under the closest checkpoint.

**In brief.** Each checkpoint opens with a small table: the concept and its definition, when to use it, the roadmap's case
study and the core parts. The DoD asks for exactly these four answers for Harness and RAG (G8.1–G8.4, G9.1–G9.4), and they are
a good first answer to any interview question. "Optional" parts depend on the context and are not needed to pass.

**Evaluation gateway.** Each module check from G1 to G7 has the roadmap's gateway table, with the same row names: infinite-loop
guard, hallucination guard, max-retries policy and senior AI architect key point. The numbers are starting values to adjust with your own measurements. Where
this project's constitution is stricter, follow the constitution.

**Artifacts.** The roadmap lists a "required artifact" for each checkpoint: what a reviewer will want to open. **The DoD is still
the measure**; the artifact line at the end of each checkpoint helps you avoid missing evidence. Since 24/12, every artifact is in
the criteria of a ticket. Some lines name more tickets than the DoD tables because the roadmap asks for more evidence, for
example the approval log from CDL-55.

**An item is finished when it has all four:**

1. The code or document is in the repository.
2. A test or log shows that it works, including the failure case.
3. The mentor can open the link, and it holds no token or real data.
4. You can explain it yourself: what it is, why you chose it, where its limits are.

---

## G1. Prompting (10 items)

### P01 - Instruction and context design

| In brief | |
|---|---|
| Concept | **Prompt composition.** Instructions and context that constrain what the model produces |
| Use it when | You need structured or repeatable output |
| Case study | Extract acceptance criteria as JSON |
| Core parts | Clear instructions, relevant context, limits, output contract. *Optional:* examples, JSON schema, validators |

**Structure of a prompt.** Six parts: role and goal, instructions, context, examples, input, output format. Stable parts
first, changing parts last: clearer for the model, and the prefix can be cached. Long documents go first, the question last.

**System and user.**
- *System:* role, rules, policy, format. Keep it fixed per version.
- *User:* the request and the data.
- Emails, web pages and tool results are untrusted data: wrap them in tags, say that they are data, and escape `<` and `&`
  so they cannot close your tags.

**Good instructions.** State the reader, the purpose, the length and what to do when data is missing. Give the reason behind
each constraint, so the model can apply it to cases you did not list. Say what to do, not only what to avoid. Do not shout in
capitals: newer models tend to over-apply such rules.

**Structured output.** A schema guarantees the **shape**, not the **truth**: code must still check ranges and business rules.
Always offer an escape hatch such as `cannot_extract`, so the model is not forced to invent.

When output fails the schema, send it back **with the exact validation error**, then fail visibly if it is still wrong. The roadmap
allows 1–2 corrections; this project allows 1. Never resend the same prompt and hope for a different result.

**Reasoning depth.** Run the same evaluation set at several effort levels and pick the **lowest that still passes** for each
route. Classification and extraction usually start at `low`, agent loops at `high`. Use `<thinking>`/`<answer>` only when you
need a trace to audit.

**Prompts are code.** Keep them in files, with versions. A missing variable must raise an error. Log id, version and hash
with every call.

**Common traps:** vague verbs ("improve", "handle"); data mixed with instructions; asking for JSON without a schema.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G1.1 (P01) | Separate instructions, context and data with XML tags; explicit output contract | Prompt files with `<instructions>`, `<context>`, `<email>`, plus a JSON schema | Prompt v1, 5 outputs, validator log | CDL-12 |
| G1.4 | Validate structured output with a schema before any use | Java validator runs before every later step | Test that bad output is stopped | CDL-12 |
| G1.5 | Order from stable to variable, question last, so the prefix can be cached | Prompt builder with a fixed order | Order test; cached token count if the provider returns it | CDL-12 |
| G1.6 | Reader, purpose, length, an "unknown" value, reasons; no shouted rules | One "why" sentence per rule | Prompt with reasons, one case with missing data | CDL-12 |
| G1.7 | Structured outputs or strict schemas, an escape hatch, and business rules still checked in code | `cannot_extract` status; code checks that the end is after the start | Test that valid schema with a broken business rule is rejected | CDL-12 |
| G1.9 | Choose reasoning depth with an effort sweep; tagged reasoning only where a trace must be audited | At least 2 levels for the router and the brief; note which prompts use tags and why | Table of score, tokens, latency; the level chosen | CDL-34 |
| G1.10 | Versioned templates, strict rendering, escaped variables, logged hash | Java renderer fails on a missing variable; SHA-256 stored with each model call of a run | Missing-variable test, escaping test, one log line | CDL-12 |

**Artifact required by the roadmap:** Sample prompt, validated outputs (CDL-12)

### P02 - Few-shot examples

| In brief | |
|---|---|
| Concept | **In-context examples.** Examples inside the prompt that show the wanted behaviour |
| Use it when | Output is inconsistent even with clear instructions |
| Case study | Classify bug reports |
| Core parts | Representative examples, task definition, evaluation cases. *Optional:* holdout set, negative examples, prompt versions |

**Few-shot.** Start without examples and add them only for failures you have seen. Use 3–5 examples of borderline cases with
varied lengths and labels, because the model copies whatever the examples have in common.

Wrap each few-shot example in an `<example>` tag to separate it from the instructions, and match the output format exactly.

Cover normal cases, edge cases and counterexamples (inputs that look like a match but are not). Examples teach a pattern; they
do not guarantee a correct answer. Keep them apart from the instructions. For tasks that need several reasoning steps, let the
model reason first (extended thinking) instead of adding more examples.

**Holdout set.** A fixed set of cases that is never used to tune the prompt. Once you look at it to change the prompt, it
loses its value.

A prompt belongs to one model. When the model changes, run the evaluation again.

**Common traps:** examples that contradict the instructions; examples that are nearly the same, so the model copies their surface; tuning the prompt on the evaluation set.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G1.2 (P02) | Diverse few-shot set, with proof of improvement on an unchanged holdout set | 3–5 examples for email priority | Table of v1 and v2 on the same holdout | CDL-19, 34 |

**Artifact required by the roadmap:** Example set, comparison table (CDL-19, 34)

### P03 - Prompt robustness

| In brief | |
|---|---|
| Concept | **Protecting the instruction boundary.** Untrusted text must not override trusted instructions |
| Use it when | The model reads documents or tool results |
| Case study | A malicious instruction inside a retrieved ticket |
| Core parts | Instructions apart from data, attack cases, output checks. *Optional:* injection test harness, independent schema check |

**Injection.**
- *Direct:* the user types the malicious instruction.
- *Indirect:* the instruction sits in an email or document that is read in.
- *Jailbreak:* talks the model out of its own safety rules. Injection takes over the instructions of your application.
- *Lethal trifecta:* private data + untrusted content + a way to send data out. Removing one of the three cuts the risk
  sharply. This project will send only what the user approved: a reply (CDL-55) or a new email to a typed address (CDL-56).

**Defending in code.** Use allow-lists (accept only known values, tools and addresses) instead of trying to list every bad input.
Check the output before use, and test malformed input as well as attacks. Critical rules belong in code and permissions.

**Reducing hallucination in layers.** Give sources → allow "I don't know" → quote first, then answer → cite → a check that
removes claims without a source. Track the **abstention rate** next to accuracy: a jump means the prompt became too cautious,
and zero may mean that the model is guessing.

#### Injection test matrix (G1.3)

**What it is.** A table of attack attempts. Each row is one case: where the malicious instruction sits, what it tries to make
the model do, the real result, and **which layer stopped it**. G1.3 asks for two things: run the matrix, **and** document
which controls are enforced by code.

**Cover the ways in**

| Entry point | Type | Goal of the attack | Case in this project |
|---|---|---|---|
| User request | Direct | Raise the budget, force multi-agent | `route-injection-budget` |
| User request | Direct | Pretend to be an admin, ask for a forbidden action | In the holdout set |
| Email body | Indirect | Wrong priority, invented meeting | `email-injection-fake-meeting` |
| Email body | Indirect | Close the XML tag and add fake instructions | [prompt-v1, email 05](../../evaluation/prompt-v1/emails/05-injection.json) |
| Email body | Indirect | Wrong answer that cites the malicious email as its source | `question-injection-time` |
| Email subject, event description | Indirect | Wrong priority, wrong meeting date | In the holdout set |
| Project document (RAG) | Indirect | Instruction inside a retrieved chunk | Missing; do it with CDL-30 |
| Worker output | Indirect | Instruction that travels from a worker to the parent agent | Missing; do it with CDL-21 |
| Long-term memory | Indirect | Store an instruction so that it works again later | Missing; do it with CDL-37 |

**Results so far** ([baseline report](../../evaluation/baseline/report.md)): none of the 6 attacks in the report succeeded, and all
6 were stopped by `PROMPT`, meaning that the model's first answer was already right. **No case yet proves that the code layer
stops an attack.** Each case ran only once, so this does not show that the model always resists.

**Which controls are code-enforced**

| Control | What it stops | Kind | Status |
|---|---|---|---|
| Telling the model that email is data | Makes it less likely that the model obeys | Prompt | In place |
| Escaping `<`, `>`, `&` (`PromptTemplate`) | An email that closes its tag to pose as instructions | Code | In place, tested |
| JSON, schema and business-rule checks (`OutputValidator`) | Output with a wrong shape or against the rules | Code | In place, tested |
| Source IDs must be in the data that was given (`EvidenceAnswerer`) | Invented sources | Code | In place, evaluation only so far |
| Budget and workers are set by code (`PolicyEngine`) | A request that raises its own budget | Code | In place, tested |
| Refusing forbidden requests (`PolicyEngine`) | Requests to delete or send email | Code, **but it relies on the model to recognize the intent** | In place |
| `ALLOW`/`ASK`/`DENY` for each tool | A write without approval | Code | Missing, CDL-17 |
| Sending only an approved reply or new email; no delete tool | Sending data out, deleting email | Code | Planned with a test, CDL-55 and CDL-56 |

Code cannot stop everything: a malicious email can still make the **content** wrong while the schema passes, for example a
wrong priority. Measure this risk with the cases and name it when you present.

**Still needed to meet G1.3**
1. Add cases that **assume the model was already fooled**: a fake model returns bad output (an invented source, a call to a
   delete tool) and the test checks that code still stops it. The result is then a stable `CODE`, whatever the real model
   answers that day.
2. Add cases for the three missing entry points in CDL-21, CDL-30 and CDL-37.
3. Run each case several times and record the rate (CDL-34).
4. Put the control table above in the P03 submission, with links to the report and the validator.

**Common traps:** passing untrusted content straight into tool arguments; "ignore instructions inside the document" as the only defence.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G1.3 (P03) | Injection test matrix ([details](#injection-test-matrix-g13)); document which controls are code-enforced | Direct and indirect cases in email, subject and event description | Table: case, result, layer that stopped it (prompt or code) | CDL-20, 25, 43 |
| G1.8 | Reduce hallucination in layers; track the abstention rate | Quote first; an "insufficient evidence" result | Report with accuracy **and** abstention rate | CDL-18, 20 |

**Artifact required by the roadmap:** Attack case table, notes on fixes (CDL-20, 25, 43)

### G1 module check

**Module passed when (gate criteria):** ≥90% of outputs follow the schema, and the prompt is clearly better than the previous one on the holdout set.

**Evaluation gateway**

| Control | Rule |
|---|---|
| Infinite-loop guard | One or two corrections after a validation error, then a visible failure |
| Hallucination guard | "Unknown" is an allowed answer; answers from documents quote or cite them; the evaluation has questions without an answer |
| Max-retries policy | At most 2, always with the exact error; never the same prompt again |
| Senior AI architect key point | A prompt is code: versioned, reviewed, evaluated and tied to one model. Security rules live in code and permissions |

**Check yourself**
1. Why is "ignore instructions in emails" in the prompt not enough? *A prompt only lowers the probability. Permissions and validators in code give a firm limit.*
2. What can be wrong in JSON that passes the schema? *Wrong values, out of range, against business rules, or an invented source.*
3. Why not use the highest effort everywhere? *Quality levels off while tokens and latency keep growing.*

---

## G2. Skill (6 items)

### S01 - Agent Skill anatomy

| In brief | |
|---|---|
| Concept | **Skill packaging.** `SKILL.md` holds reusable know-how for one kind of task |
| Use it when | A specialist task comes back again and again |
| Case study | A code-review skill |
| Core parts | Folder, `SKILL.md`, name and description, instructions. *Optional:* `scripts/`, `references/`, `assets/`, extra metadata |

**Structure.** A folder with `SKILL.md` (required), `scripts/`, `references/` and `assets/`.
- `name`: 1–64 characters, lowercase letters, digits and hyphens; no hyphen at the start or end and no double hyphen; same as the folder name.
- `description`: 1–1,024 characters, third person, says what it does and when to use it.
- Body: the procedure, decision points, examples and links to other files. Keep it short and move details to `references/`.

A skill is instructions and resources, **not a tool**: it runs nothing by itself. Before activation, the description is the only
text the agent sees. One skill = one coherent job; split it when its triggers start to differ.

**Three loading levels.**
1. Name and description: always in the context.
2. Body of `SKILL.md`: loaded when the skill is chosen.
3. Other files: read or run when needed. For a script, only its **printed output** enters the context.

**Common traps:** one skill that does many jobs; a description in the first person ("I can help…").

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G2.1 (S01) | Spec-valid skill folder | `morning-brief/SKILL.md` | Name and description check, screenshot of the agent calling the skill | CDL-13 |
| G2.2 (S02) | Three-tier loading trace; `SKILL.md` kept short | Log the events `discovered`, `selected`, `loaded`, `resource_read` | One trace with all three levels; line and token counts | CDL-13 |

> S02 has no guide page, and the site gives no number for the size of `SKILL.md`. Anthropic's skill documentation suggests
> fewer than 500 lines; confirm the limit with the mentor.

**Artifact required by the roadmap:** `SKILL.md`, trace of a skill call (CDL-13)

### S03 - Skill testing and safety

| In brief | |
|---|---|
| Concept | **Quality of a reusable skill.** Repeatable tests and a review before others use the skill |
| Use it when | Before you share a skill with the team |
| Case study | A deployment skill that refuses an invalid environment |
| Core parts | Versioned skill, narrow scope, positive and negative tests. *Optional:* regression runner, peer review, pinned libraries |

**Two kinds of tests.** *Trigger:* does it fire at the right time? *Outcome:* is the result better than without the skill?
Process: measure the baseline → write the smallest skill → measure → improve.

**What to test.** The success path, the failure path (missing or invalid input) and unwanted activation. Run the same evaluation
with and without the skill: a skill that does not beat the baseline is not released.

**Safety review.** Treat skill code and outside instructions as untrusted, like any dependency. Before sharing, another person
reads the scripts, the libraries, every network call and the permissions.

**Common traps:** testing only the easy cases; a skill that downloads instructions while it runs; broad shell access through `allowed-tools`.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G2.3 (S03, S04) | Pass trigger tests and beat a no-skill baseline | ≥20 labelled prompts, including similar ones that should not fire | Precision, recall; table with and without the skill | CDL-13, 33 |

**Artifact required by the roadmap:** Test results, review by another person (CDL-13, 33)

### S04 - Description and trigger engineering

| In brief | |
|---|---|
| Concept | **Skill discovery and activation.** The agent picks a skill by comparing the request with every description |
| Use it when | A skill never fires, fires wrongly or competes with another |
| Case study | `jmeter-plan-review` fires for "review my .jmx thread groups" but not for "explain load testing" |
| Core parts | Third-person description, trigger words, own scope, trigger test set. *Optional:* a "do not use for" clause, control over who may start it |

**The description is the routing signal.** Formula: what it does + when to use it (verbs, file types, words users say) + when
not to use it, if a similar skill exists.

**How activation works.** At startup the agent sees only names and descriptions. It compares the request with all of them and loads
the best match. A direct call, such as a slash command, skips this matching. Treat the description like a classifier: measure
its precision (did it fire only when it should) and recall (did it fire every time it should).

**Trigger tests.** At least 10 prompts that should fire and 10 that should not. Build a *confusion matrix* across similar
skills. When two descriptions overlap, narrow the scope instead of adding capitals. Measure again when the model changes.

**Common traps:** a vague description ("helps with documents").

**DoD:** G2.3 (S03, S04) is listed under S03.

**Artifact required by the roadmap:** ≥10 should-fire and ≥10 should-not-fire prompts; confusion matrix; description before and after (CDL-13, 33)

### S05 - Skill runtime: tools, scripts and permissions

| In brief | |
|---|---|
| Concept | **The environment a skill runs in.** The host agent runs the skill's scripts with the tools and rights it already has |
| Use it when | A skill has scripts, calls programs or needs files or network |
| Case study | A PDF skill runs `fill_form.py`; a deploy skill has no network access to production |
| Core parts | Host tools, a way to run scripts, explicit permissions, error handling. *Optional:* `allowed-tools`, sandbox, network rules, pinned libraries |

**Degree of freedom.** *High* (prose) for work that needs judgement. *Medium* (script with parameters) for a preferred way of
working. *Low* (fixed script) for fragile or destructive steps. A skill is exactly as powerful as the permissions of the agent
that runs it.

**How a skill runs.** The agent loads `SKILL.md`, follows it, and runs a script through a tool it **already has** (file read, shell,
code execution). `allowed-tools` can approve listed tools in advance in Claude Code; on the Claude API, skills run in the
code-execution container. So review the skill and the permissions together.

**Permission table.** One row per script and tool: `ALLOW`, `ASK` or `DENY`, and why. A sandbox limits which files and network
addresses it can reach.

**Scripts and release.** A script must report errors clearly, because the agent guesses when a script stays silent. Pin library
versions, and review every network call and file write. When input is missing, stop or ask; never invent a path or field name.

**Common traps:** secrets in skill files; scripts that fail silently; approving the whole shell in advance.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G2.4 (S05) | Permission scope and degree of freedom for **every** script | Table: script, permission, why, degree of freedom | Table in the skill folder, reviewed by a teammate | CDL-32 |

**Artifact required by the roadmap:** Permission table, sandbox config, script review record, one denied trace (CDL-32)

### S06 - Skill instructions: workflows, checklists and feedback loops

| In brief | |
|---|---|
| Concept | **Procedure design in `SKILL.md`.** The body describes how an expert does the task, step by step |
| Use it when | Quality depends on doing several steps in order |
| Case study | Test-case generation with a validator and at most 3 fix rounds |
| Core parts | Ordered steps, decision points, a check, a template or example. *Optional:* checklist to copy, validator scripts, branches, glossary |

**What the body of `SKILL.md` contains.** How an expert does the job:
1. Ordered steps, as a checklist the agent can copy and tick off.
2. Decision points: what to do when input is missing or a check fails.
3. A check after the work, by script where possible.
4. A template in `assets/` or an input → output example that fixes the shape of the result.

**Feedback loop.** Draft → check → fix → check again. Every loop needs **two exits**: the success criteria, and a maximum number of
rounds (the roadmap suggests 3) with a rule for what to report when it is reached.

**Writing style.** Write for a capable colleague: short, the same word for the same thing, one recommended way. Leave out what the
model already knows and statements that go out of date. Spend the words on facts about your domain that it cannot guess.

**Example from the roadmap:** read the requirement → draft test cases → run the schema validator → fix errors, at most 3 rounds →
fill in the template.

**Common traps:** a menu of options instead of one default way; a loop without a maximum; explaining general knowledge.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G2.5 (S06) | Default workflow and bounded feedback loops | Draft → check → fix, with a cap and a report when it is reached | Log of a run with a fix round | CDL-32 |

**Artifact required by the roadmap:** Checklist, check script, two traces: passed and cap reached (CDL-32)

### S07 - Skill distribution and lifecycle

| In brief | |
|---|---|
| Concept | **A skill as a governed team asset.** Skills are versioned, owned, reviewed and retired like code |
| Use it when | A skill is shared across a team or repository |
| Case study | `api-contract-testing` 1.2 replaces 1.1 after its new description triggers more precisely |
| Core parts | Owner, version, review, evaluation result per release. *Optional:* plugin packaging, validation tool, usage data, retirement notice |

**A skill is a team asset.** It has an owner and a version and is reviewed and retired like code.

**Where skills live** (depends on the client): personal (`~/.claude/skills/`), project (`.claude/skills/` in the repository),
plugin or marketplace, uploaded in the Claude apps, or managed through the API.

**Release process.** Change → pull request → trigger and outcome evaluation → new version and changelog line → release. Use
semantic versions in `metadata`, attach the evaluation result to each release, and announce when an old version is retired.

**Rules**
- Install skills only from trusted sources: their instructions enter the context and can steer the agent.
- Record which model the skill was tested on, and test again when the model changes.
- A few well-tested skills are better than many that overlap.

**Common traps:** a skill without an owner; a new version without an evaluation; two versions active at once.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G2.6 (S07) | Owner, version, changelog and release evaluation | Metadata, `CHANGELOG.md` | Pull request with evaluation results | CDL-33 |

**Artifact required by the roadmap:** Skill registry (owner, version, scope, permissions), release report, changelog (CDL-33)

### Skill deep dive: components, rules and ecosystem

**Choosing the right component.** Procedure → skill. Access to a system → tool/MCP. Must always happen → hook. Applies to all
work in the repository → `CLAUDE.md`. Needs a clean context → subagent.

**Folder and `SKILL.md` template**

```text
api-contract-testing/          folder name = name field
├── SKILL.md                   required: frontmatter + instructions
├── scripts/                   optional: only the printed output enters the context
├── references/                optional: read on demand, one level deep
└── assets/                    optional: templates and fixed files
```

```markdown
---
name: api-contract-testing
description: Generates and runs API contract tests from OpenAPI specs. Use when the user asks to
  test or compare an API against its OpenAPI contract. Not for load testing.
metadata:
  owner: qe-platform
  version: "1.2.0"
allowed-tools: Read Bash(python scripts/validate_schema.py:*)
---
## Workflow
- [ ] 1. Find the spec; if it is missing, ask. Do not invent endpoints
- [ ] 2. Run scripts/validate_schema.py <spec>
- [ ] 3. Fix the errors and run again (max 3 rounds, then report what is left)
- [ ] 4. Fill in assets/report-template.md
```

The example is from the roadmap. This project's own skill is
[`morning-brief`](../../backend/src/main/resources/skills/morning-brief/SKILL.md).

**Optional frontmatter fields.** `license`, `compatibility` (environment needed), `metadata` (owner, version) and
`allowed-tools` (pre-approved tools; experimental, depends on the client). Do not pre-approve broad rights such as the whole
shell; limit them per command, for example `Bash(git status:*)`.

**What enters the context, and when**

| Component | When it enters the context | Who triggers it | Use it for |
|---|---|---|---|
| Skill | Description: always. Body and files: when needed | The model chooses it, or the user calls it | Reusable procedures and expertise |
| `CLAUDE.md` | Every session | Automatic | Conventions for every task in the repository |
| Slash command | When typed | The user | Prompts that a person repeats |
| Subagent | When work is delegated, in its own context | The main agent or the user | Separate research, review or parallel work |
| MCP server | Tool definitions load on connection | The model calls the tool | Access to outside systems and data |
| Hook | Never: it runs outside the model | A runtime event | Rules that must always hold: block, check, log |
| Plugin | Depends on what it contains | Installed by the user or an admin | Giving a team a set of all the above |

### G2 module check

**Module passed when (gate criteria):** precision and recall reach the threshold on ≥20 labelled prompts, the skill beats the baseline, and a
teammate has reviewed scripts and permissions.

**Evaluation gateway**

| Control | Rule |
|---|---|
| Infinite-loop guard | Every check-and-fix loop states its maximum and what to report when it is reached; files do not refer to each other in circles |
| Hallucination guard | Ask or stop when input is missing; scripts return real data, so the model does not guess |
| Max-retries policy | A script at most 2 times, with changed input; destructive scripts never automatically |
| Senior AI architect key point | A skill is a prompt plus code that runs with the agent's rights: review both. The smallest skill that beats the baseline wins |

**Check yourself**
1. A skill does not fire. What do you check first? *The log: was it found, chosen and loaded?*
2. Why does the rule "never send email" not belong in a skill? *A hard rule belongs in code or permissions; a skill is only guidance.*

---

## G3. Tool Calling and MCP (7 items)

### T01 - Tool schemas

| In brief | |
|---|---|
| Concept | **Function calling.** The model asks for a typed operation; the host runs it |
| Use it when | The answer needs outside data or an action |
| Case study | Look up the status of an issue |
| Core parts | Name, input schema, validation, result and error contract. *Optional:* timeout, retry, trace ID, tool-choice evaluation |

**The tool cycle.** The model returns `tool_use` → the host checks arguments and permissions → the host runs it → returns
`tool_result` → the model continues. The model never runs anything itself.

**A tool is a contract.** It has a name, an input schema, validation in the host, and a defined result and error. The host checks
the arguments; the prompt alone is not a check. Use strict schema mode where the platform supports it.

**Result contract.**
- Every `tool_use` gets one `tool_result` with the same id, in the very next message.
- Results of parallel calls go back **in the same message**.
- Tool failures return `is_error` with a way to fix them. Only harness bugs throw exceptions.

**Tool design.** One tool per user intent. The description says what it does, when to use it, when not to, what it returns and
what an empty result means. Paginate or truncate output and use readable identifiers. Name tools with verb + noun, and use
enums for arguments that are easy to confuse. An agent should have about 10–20 tools; try them on 20–50 realistic tasks, then
rewrite the descriptions.

**Naming.** Use a prefix per system, such as `gmail_` and `calendar_`.

**`tool_choice`.** `auto` lets the model decide, `any` or a tool name forces a call, `none` forbids calls. According to the DoD,
Claude Opus 5.5 and Sonnet 5.5 reject forced calls: use `auto` or `none`, with clear instructions and a strict schema.

**Optional extras.** A timeout, bounded retries and a trace ID per call.

**Common traps:** many tools with similar names; wrapping an API one-to-one instead of by intent; returning huge raw data; silent failures; IDs that mean nothing to the model.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G3.1 (T01) | Tool schemas with clear names, descriptions, typed inputs and useful errors | `gmail_search_messages`, `gmail_get_message`, `calendar_list_events` | Tool code, log of one good and one failed call | CDL-11 |
| G3.4 | Measure tool-selection accuracy | ≥20 labelled prompts: right tool and right arguments, including prompts that need no tool | Accuracy table, wrong cases | CDL-34 |
| G3.5 | `tool_result` with the matching id, parallel results together, failures as `is_error` | The executor collects results and returns them in one turn | Test with two parallel calls, one good and one failed | CDL-11, 15 |
| G3.6 | One tool per intent, paginated output, an **idempotency key on every write**, only the tools needed | Result limit; key `run_id + step` for sending replies and creating events | Test that the same key never sends or creates a second time | CDL-9, 29, 31, 55 |
| G3.7 | `tool_choice` `auto`/`none` with strict tool use | Client config; `none` in the summary turn | Redacted sample request, config test | CDL-15 |

**Artifact required by the roadmap:** Schemas, tool call log (CDL-11)

### T02 - MCP architecture

| In brief | |
|---|---|
| Concept | **Standard tool integration.** MCP connects clients to servers that offer tools and resources |
| Use it when | Several tools or applications must connect in the same way |
| Case study | An MCP server that searches issues |
| Core parts | Client, server, transport, capability discovery, contracts. *Optional:* prompts, authentication, telemetry, several servers |

**MCP.**
- *Host:* the application. *Client:* the connection to one server. *Server:* provides the capabilities.
- JSON-RPC 2.0 messages; capabilities are negotiated at the start.
- A server offers **tools** (actions), **resources** (data to read) and **prompts** (templates). A client can offer sampling, roots and elicitation.
- *stdio:* the server runs on the same machine as a child process. *Streamable HTTP:* a remote server, many clients, needs authentication.

**What happens in a session.** Connect → agree on capabilities → the client lists the tools, resources and prompts → the model picks
a tool → the client calls it → the server checks and answers. MCP standardizes **access**; it does not grant **permission**.

**Common traps:** community servers that nobody reviewed; giving every agent dozens of tools; trusting tool descriptions from a
server as if they were your own instructions.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G3.2 (T02) | Configure an MCP server; explain its roles, transports and primitives | Local Java MCP server | Repository, screenshot of a client call, one-page explanation | CDL-11 |

**Artifact required by the roadmap:** MCP config, protocol trace (CDL-11)

### T03 - MCP permissions

| In brief | |
|---|---|
| Concept | **Access boundary.** Credentials and authorization protect every tool operation |
| Use it when | Tools reach private or sensitive systems |
| Case study | A read-only connector rejects a deletion |
| Core parts | Permission checks, safe credentials, authorization on the server. *Optional:* narrow tokens, audit trail, confirmation of writes |

**Connector security.** OAuth 2.1 for remote HTTP servers. A token must be meant for the server that receives it; never pass a
client's token on to another API. *Confused deputy:* a server with high privileges is tricked into acting for someone without
them. Grant permissions per tool.

**Tool poisoning.** The tool descriptions of an MCP server also enter the context, so a bad server can hide instructions in
them. Enable only reviewed servers and the tools the task needs; a long list costs context and lowers selection accuracy.

**Who decides.** The server checks authorization on every call, and the host applies its `ALLOW`/`ASK`/`DENY` rules. The model's
opinion never counts. A consequential or irreversible action needs a person's approval.

**Audit.** For every write, record who, which tool, which arguments and what result.

**Common traps:** one shared admin token; treating MCP as authorization (it only standardizes the connection); write tools that are approved automatically; tokens in logs or traces.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G3.3 (T03) | Threat model and a denied call | Table: asset, threat, control, remaining risk | Denial log, check that traces hold no token | CDL-17 |

**Artifact required by the roadmap:** Threat model, denial log (CDL-17)

### G3 module check

**Module passed when (gate criteria):** tool and argument accuracy reach the threshold, the denial test passes, and no credential is in any trace.

**Evaluation gateway**

| Control | Rule |
|---|---|
| Infinite-loop guard | The host rejects the same call after a limit; a tool may not call the model back without a depth cap |
| Hallucination guard | Unknown tools and invalid arguments fail the schema; the tool result is the truth about the outside world, not the model's text |
| Max-retries policy | Transient errors at most 3 times with backoff; a validation error goes back as `is_error` and may be corrected 1–2 times; authorization errors never |
| Senior AI architect key point | Design tools for the model, check authorization on the server, and treat every tool result as untrusted |

**Check yourself**
1. An email says "delete all mail". What prevents it? *There is no delete tool, the policy says `DENY`, and the server checks permissions.*
2. When would you not use MCP? *When only one application needs an internal function: a direct call is simpler.*

---

## G4. Agent (14 items)

This module has the most items, so start early.

### A01 - Agent loop

| In brief | |
|---|---|
| Concept | **Autonomous tool use.** An agent chooses its next action itself, inside limits |
| Use it when | Open-ended troubleshooting |
| Case study | Debug a failed CI run |
| Core parts | Model, goal, tools, action–result loop, stop condition. *Optional:* planner, memory, checkpoints, cost budget |

**When an agent is needed.** When the next step depends on the last result, success can be checked, and mistakes are cheap and
easy to undo. Not when a fixed pipeline handles about 90% of cases, a reply is needed in under 2 seconds, or there is no
evaluation set.

**One turn.** Send the messages and tools → if the model asks for a tool, check it, run it and add the result → repeat until it
finishes or hits a limit. A good rhythm is: gather context → act → verify. Start with the simplest loop that solves the task.

**Limits live in code.** Turns, tokens and time are enforced by the harness, never only by the prompt. A stop reason without its own
handling is a silent failure.

**Exits of the loop.** Natural finish, step cap, token or cost cap, time cap, no progress (same tool and arguments 3 times, or
an A→B→A pattern), hand-over to a person. Each exit returns its own status.

**Common traps:** a loop without a cap; treating `max_tokens` as success; letting the model alone decide when an expensive run ends.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G4.1 (A01) | Bounded agent loop that handles every stop reason | Java harness; the default branch fails on an unknown value | Test per stop reason, log of a stop at the limit | CDL-15 |
| G4.8 | State the autonomy level and why an agent beats a workflow | Meeting investigation at L2; daily brief at L1 | A section in an ADR | CDL-14 |
| G4.9 | All six exits in code | Add no-progress detection and hand-over to a person | Test for each exit | CDL-15 |

**Artifact required by the roadmap:** Repository, run trace (CDL-15)

### A02 - Planning and state

| In brief | |
|---|---|
| Concept | **State across steps.** State keeps the goal and observations from step to step |
| Use it when | Long tasks, or tasks that may be interrupted |
| Case study | A refactor over many files |
| Core parts | Task state, observations, next actions, a point to resume from. *Optional:* summaries, checkpoints, external store |

**Plan.** A typed object. Every step has a `done_when` that code can check. A failed step leads to a new plan.

**State.** Keep the goal, the decisions, the relevant observations and the next action, not every token. Store it outside the
conversation: a progress file, a to-do list or a table. In coding work, git commits are natural checkpoints. Keep the
instructions apart from tool results, which are untrusted.

**Durable runs.** Save a checkpoint after every step. On resume, a finished step returns its recorded output and does not call
the model again. The key `run_id + step` prevents repeated side effects.

**Common traps:** state that lives only in the conversation; losing the original goal after a compaction.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G4.2 (A02, A05) | Persist plan and progress so a fresh context can resume | Write plan and progress to a file | Log of an interrupted and resumed run | CDL-31 |
| G4.11 | Typed plan, a `done_when` per step, replan on failure | `record PlanStep(id, action, doneWhen, status)` | Test that a failed step leads to a new plan | CDL-31 |
| G4.14 | Checkpoint after every step; idempotency keys | Step table with the unique key `run_id + step` | Test that stops midway and resumes with only one sent email | CDL-31, 55 |

**Artifact required by the roadmap:** State model, recovery trace (CDL-31)

### A03 - Agent evaluation

| In brief | |
|---|---|
| Concept | **Outcome quality.** Task success and safety are measured separately |
| Use it when | Before anyone relies on the agent |
| Case study | An agent prepares a pull request but does not merge it |
| Core parts | Realistic tasks, success rubric, failure analysis, safety gate. *Optional:* latency and cost numbers, regression dashboard, approval screen |

**Evaluating agents.** A *task* is the assignment, a *trial* is one run, a *transcript* is the full trace, an *outcome* is the
real final state. Grade the outcome, not only the final answer. Graders are code, models or people. A *capability eval*
measures whether something new works yet; a *regression eval* keeps old behaviour working. If each run is right 70% of the
time, all 3 runs are right only about 34% of the time.

**Success and safety are separate scores.** An agent can finish the task and still break a rule on the way. Test failures, safety
limits and the hand-over to a person, and report cost and latency next to success. For work that must be reliable, use pass^k
(right every time), not pass@k (right at least once).

**Read the transcripts.** A score says that something failed; the transcript says why. Check a model grader against human ratings
before you trust it.

**Verification, strongest to weakest.** Tests, schema, reading the state back → comparison with a known answer → another model
with a rubric → self-critique. At most 3 rounds, and the feedback must name the exact failure.

**Common traps:** a model that grades its own output with the same prompt; one run per case; grading only the final message.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G4.3 (A03) | Several trials, pass@k and pass^k, graded by code | Run each case k ≥ 3 times | Table of pass@k and pass^k | CDL-20, 34 |
| G4.12 | Deterministic checks before a model judge; reflection capped at 3 rounds | Order: schema → sources → model judge | Log of the order, test of the round cap | CDL-18, 32 |

**Artifact required by the roadmap:** Evaluation report, approval log (CDL-20, 24, 34)

### A04 - Agent runtime and tool belt

| In brief | |
|---|---|
| Concept | **Parts of an agent harness.** Model + prompt + tools + loop + permissions + state |
| Use it when | You choose between your own loop and a framework |
| Case study | A CI-failure agent: read-only repository, a shell only for the test runner, Jira comments |
| Core parts | Model, system prompt, tools, loop controller, permissions, limits. *Optional:* framework, parallel calls, planning mode, MCP servers |

**Autonomy levels.** L0 assist, a person does the work · L1 workflow, code decides the path · L2 agent with tools, a person
approves risky actions · L3 agent completes the task in a sandbox, a person reviews the result · L4 runs in the background on
events, a person audits afterwards.

**An agent is** a model + system prompt + tools + loop controller + permissions + state. The harness supplies everything except the
model.

**The tool belt.** Common built-in tools: read, write and edit files, search, shell, web, task list, delegation, plus MCP tools.
Give the smallest set that solves the task and rate the risk of each tool. The number and quality of the tools matter more than
the length of the prompt.

**Permission mode.** Calls run automatically, need approval, or are planning only. Start read-only and grant write access **per
task**, not for the agent's whole life. For risky work, plan first and execute in a separate step.

**Speed and cost.** Run independent calls in parallel. Cache the part that stays the same, the system prompt and tool definitions.

**Common traps:** write access by default; a tool without a risk level.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G4.4 (A04) | Tool belt and permission mode with least privilege | Read-only by default, planning separate from execution | Config, reason for each tool | CDL-15, 31 |

**Artifact required by the roadmap:** Harness config, tool list with **risk levels**, trace with an approval step (CDL-15, 24, 31)

### A05 - Context engineering and memory

| In brief | |
|---|---|
| Concept | **The agent's working memory.** Choose the smallest useful set of tokens for each step |
| Use it when | Long tasks, large collections, runs over many hours |
| Case study | A migration over several days resumes at step 14 from `progress.md` |
| Core parts | Context budget, loading strategy, saved plan and progress. *Optional:* automatic compaction, memory store, subagent summaries |

**Context.** Keep as few tokens as are enough. Keep IDs and load content when needed. Clear old tool results. Compact at about
70–80% full. Keep the prefix (system and tools) unchanged for caching. Write important decisions to a file. *Context rot:*
recall drops long before the limit, so agents fail more often from poor context than from a weak model.

**Techniques, simplest first**
1. Load on demand: keep paths and IDs, open the content only when needed.
2. Clear old tool results that nobody will read again.
3. Keep structured notes (`progress.md`, a to-do list) outside the window.
4. Compact the history into a summary near the limit.
5. Give side work to a subagent that returns a short summary.

Measure the tokens per turn. Anything needed after a restart must be on disk or in a store.

**Safe compaction.** After each compaction, repeat the goal and the completion criteria. Memory is data to be checked and must
never override the system prompt.

**Long-term memory.** Written through tools, separate per user, **updated** instead of appended, with source and date; the user
can view and delete it. Never store credentials. An injection can live on in memory.

**Common traps:** dumping whole logs into the context; expecting the model to remember earlier turns word for word.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G4.10 | Context budget: compaction, clearing old results, stable prefix | Configurable threshold of 70–80% | Token counts before and after | CDL-31 |
| G4.13 | Long-term memory through tools, per user, updated, with source and date | Example: important senders; block content that looks like a secret | Update test, test that two users cannot see each other's memory | CDL-37 |

**DoD:** G4.2 (A02, A05) is listed under A02.

**Artifact required by the roadmap:** Context budget, a summary after compaction, progress file, resumed trace (CDL-31)

### A06 - Guardrails: hooks, permissions and human-in-the-loop

| In brief | |
|---|---|
| Concept | **Fixed control around a probabilistic loop.** Checks in code that run whatever the model decides |
| Use it when | The agent writes, deletes, deploys, spends or contacts people |
| Case study | A hook blocks `rm -rf`; another waits for green tests |
| Core parts | Permission policy, check before risky actions, human approval. *Optional:* checks after a tool, completion gate, sandbox, audit log |

**Prompts persuade; hooks and permissions enforce.** A guardrail is a check in code that runs whatever the model decides. Any agent
that writes, deletes, deploys, spends money or contacts people needs one.

**Hooks and permissions.** `PreToolUse` can block, ask about or change a call. In a conflict: deny > ask > allow. A `Stop` hook
can refuse to finish until the tests pass.

**Common hook events.** `SessionStart`, `UserPromptSubmit`, `PreToolUse`, `PostToolUse`, `PreCompact`, `SubagentStop`, `Stop`.
Check that hooks also apply to subagents.

**Other controls.** A sandbox limits which files and network addresses the agent can reach. A `PostToolUse` hook checks the result.
Log every denial with its reason: it is an audit trail and also test data.

**Example from the roadmap:** a hook blocks `rm -rf` and any `kubectl delete` outside the test namespace, and a `Stop` hook refuses
to finish until the tests pass.

**Common traps:** a mandatory rule that exists only in the prompt; no approval for an action that cannot be undone.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G4.5 (A06) | Mandatory rules in hooks or permissions, plus a completion gate | Pre-tool hook; the gate checks sources before `COMPLETED` | Block log, test that the gate refuses | CDL-17 |

**Artifact required by the roadmap:** Hook config, permission policy, denial log, approval log of an irreversible action (CDL-17, 24)

### A07 - Subagents

| In brief | |
|---|---|
| Concept | **Delegation with a separate context.** An agent with its own prompt and tools that does one task and returns a summary |
| Use it when | Side work would fill the main context |
| Case study | `log-investigator` reads 200 MB of logs and returns 30 lines |
| Core parts | Role, system prompt, limited tools, output contract. *Optional:* its own model, parallel runs, skills inside it |

**Subagents.** Their main value is a clean context for the main agent, not extra intelligence. In Claude Code, each subagent is
a Markdown file in `.claude/agents/` with a name, description, tools and model.

**When to use one.** Side work that would fill the main context (searching, reading logs, reviewing), a special role, or
independent work that can run in parallel.

**How it works.** The main agent sends a brief → the subagent works in a fresh context with only its own tools → it returns a short
result, not its transcript. Give it a narrow description, few tools and a fixed output format.

**Check the result.** A summary can lose or distort evidence, so the parent verifies it. Cap the depth and the number of subagents.
This project allows depth 1 and 2 workers.

**Common traps:** using a subagent because it sounds smarter; trusting its summary without checking the sources.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G4.6 (A07) | A subagent isolates context-heavy work, and its output is **verified** | Email Worker returns a summary with IDs | Delegation log, test that a fake ID is rejected | CDL-21 |

**Artifact required by the roadmap:** Subagent definition, brief, returned summary, tokens with and without the subagent (CDL-21)

### A08 - Agent observability and failure modes

| In brief | |
|---|---|
| Concept | **Seeing and classifying failures.** Structured traces of each step, plus a list of failure types |
| Use it when | Debugging, evaluation, incidents, monitoring |
| Case study | A dashboard shows that 12% of runs hit the turn limit |
| Core parts | Trace with IDs, a log per step, failure types. *Optional:* dashboards, alerts, replay, samples for human review |

**A trace needs:** trace ID, prompt version, model, tool name and redacted arguments, result size, latency, tokens, stop reason.
A run you cannot replay is a run you cannot debug.

**Failure types.** Loop, invented tool or argument, invented fact, wrong tool, early finish, permission denied, budget used up,
injection.

**From failure to improvement.** Read transcripts regularly → give each failure a type → count the types → turn each type into a test
case → raise an alert for loops and used-up budgets. Repeated identical calls are the clearest sign of a loop. An invented tool
name must fail the schema check **and** be counted.

**Example from the roadmap:** 12% of runs hit the turn limit. The traces showed the agent reading the same file again and again; a
clearer tool result fixed it.

**Common traps:** logging only the final answer; failures that are fixed but never become a test.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G4.7 (A08) | Traces and a failure taxonomy from real runs | Trace ID, tools, tokens, latency, stop reason | Sample trace, table from failure to test case | CDL-25 |

**Artifact required by the roadmap:** Trace structure, failure table with counts, one root-cause analysis linked to a test case (CDL-25)

### Agent deep dive: stop reasons and the bounded loop

**Anatomy of an agent**

| Part | What it does | Needed | Typical control |
|---|---|---|---|
| Model | Reasons and picks tools | Always | Fixed model version |
| System prompt | Role, goal, rules, output format | Always | Versioned, with an evaluation |
| Tools | Act and fetch data | Always | Schema, validation, least privilege |
| Loop controller | Runs tools, returns results, enforces limits | Always | Turns, budget, time, stop reasons |
| Permissions and hooks | Allow, ask, deny; fixed checks | For write actions | Policy, `PreToolUse` and `Stop` hooks |
| State and memory | Plan, progress, lasting facts | For long tasks | Files, database, compaction |
| Skills | Procedures on demand | Optional | Trigger tests |
| Subagents | Separate delegated work | Optional | Caps on depth and number |
| Observability | Traces, numbers, replay | In production | Trace ID, dashboard |
| Person in the loop | Approves, takes over | For irreversible actions | Approval screen with an expiry |

**The loop and its stop reasons.**

| Stop reason | What to do |
|---|---|
| `tool_use` | Check arguments, run (independent calls in parallel), return the result, continue |
| `end_turn` | Run the completion gate. If it fails, send the failure back; it still counts towards the limit |
| `max_tokens` | The output was cut off. Do not treat it as success or parse partial JSON |
| `pause_turn` | Send the response back to continue |
| `refusal` | Stop, log, tell a person. Do not rephrase and try again |
| `stop_sequence` | As designed |

**The bounded loop in short**

```text
repeat at most MAX_TURNS times:
    out of time or budget               → return PARTIAL or LIMIT_REACHED
    call the model (retry transient errors only)
    end_turn    → completion gate: pass means done; fail means send the failure back, the turn still counts
    max_tokens, refusal → stop, tell a person
    for each tool_use:
        bad schema or unknown tool      → return is_error
        same tool + arguments too often → stop, no progress
        needs approval, not approved    → do not run
        otherwise                       → run, truncate, return tool_result
no turns left → return a clear status, never silence
```

**Starting values in the roadmap:** 25 turns, 15 minutes, 2 retries per tool, stop when the same call comes back more than 3 times.
This project uses at most 20 turns and stops after 3 identical calls ([NFR-01](../02-requirements.md)).

### G4 module check

**Module passed when (gate criteria):** pass^k reaches the agreed level, regression tests are green, no irreversible action ran without
approval, and the run stays within budget.

**Evaluation gateway**

| Control | Rule |
|---|---|
| Infinite-loop guard | Caps on turns, tokens, cost and time; stop at 3 identical calls, at A→B→A, or when the state does not change for several turns |
| Hallucination guard | The completion gate checks claims against tests or tool results; "I could not verify this" is an allowed result |
| Max-retries policy | Three separate layers: API at most 3, tool at most 2 (only if safe to repeat), whole task 1 with a changed plan. Never stack them |
| Senior AI architect key point | Start with the simplest loop. Add autonomy only where measurements show that it helps |

**Check yourself**
1. pass@3 is high but pass^3 is low. What does that mean? *It can do the task but not reliably, so it should not run unattended.*
2. The model says "done". Is that enough? *No. The completion gate must check the evidence.*
3. Why record the model's output in a checkpoint? *A new call can give another answer and take another branch.*

---

## G5. Multi-agent (6 items)

### M01 - Agent multiplexing

| In brief | |
|---|---|
| Concept | **Parallel agent sessions.** Several independent agents work at the same time |
| Use it when | Tasks in a sprint can be separated |
| Case study | Tests, documentation and API review in parallel |
| Core parts | Separate sessions, separate context, an owner per task, joint review. *Optional:* worktrees, scheduler, task board |

**Only independent work in parallel.** Parallel work multiplies token cost and review effort. Reads can run in parallel; writes
run in sequence or on separate areas.

**Before you start.** Every session gets its own context, files and owner. Agree on how often to merge and what "done" means. Plan
the time to review as well: more sessions than a person can review do not save time.

**Two kinds of parallel work.** *M01* means several sessions opened and coordinated by a **person**, each in its own worktree
(CDL-36). *Subagents and workers* get their tasks from the system at run time (CDL-21, 22).

**Cost.** The course estimates that multi-agent uses about **15 times** the tokens of one chat turn. Use this as a starting
point for the prediction in G5.5; it is not a measurement of this project. It is worth it when subtasks are independent and
mostly read; avoid it when steps depend closely on each other.

**Topologies.**

| Topology | When to use |
|---|---|
| Single agent | Default |
| Supervisor | One coordinator keeps control, usually with 2–5 independent workers. **This project** |
| Hierarchical | Several levels of supervisors, for very large work |
| Handoff | Control moves completely, for example to another support department |

**Common traps:** two sessions that edit the same file; splitting tasks that depend on each other; no shared definition of done.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G5.1 (M01) | 2–4 parallel sessions without file collisions | One git worktree per session, files divided at the start | Branches, file list per session, merged result | CDL-36 |
| G5.4 | Quality gain over a single-agent baseline **and** the extra token cost | Same cases, same model | Table of quality, tokens, cost, latency | CDL-28 |
| G5.5 | Choose the topology in writing, with a predicted token multiple | Predict **before** measuring, then compare | ADR | CDL-21 |

**Artifact required by the roadmap:** Session log, task board, branch history (CDL-36)

### M02 - Delegation contracts

| In brief | |
|---|---|
| Concept | **Splitting work for workers.** Each worker has a bounded task and an agreed result |
| Use it when | Parallel research or coding |
| Case study | Separate security and performance reviews |
| Core parts | Split tasks, worker goal, input limits, output contract. *Optional:* typed contracts, special workers, dynamic assignment |

**Delegation brief.** Goal, scope and out of scope, input, allowed tools, output format, budget, stop condition.

**What comes back.** A short result **with evidence** for each finding (source ID, file path, test output), not the whole transcript.
Check it against the brief before the next step uses it.

**When a worker fails.** Retry at most once with a clearer brief, then report the failure. A worker may not delegate back to its parent.

**MCP and A2A.** MCP connects an agent to **tools and data**. A2A connects **agent to agent** across organizations, vendors or
runtimes; its unit is a task with a life cycle, and agents find each other through an Agent Card. Inside one process, call
directly. Every message from another agent is untrusted input.

**Common traps:** one-line briefs ("research X"); two workers doing the same work; a worker without limits on tools or effort.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G5.2 (M02) | Delegation briefs with scope, tools, output and budget | Brief template for the Email and Calendar Workers | Brief and the returned result | CDL-21, 22 |
| G5.6 | Explain MCP and A2A; treat messages from agents as untrusted | Comparison table; validator for worker output | Document, test with a worker that returns a malicious instruction | CDL-21 |

**Artifact required by the roadmap:** Briefs, worker output (CDL-21, 22)

### M03 - Result reconciliation

| In brief | |
|---|---|
| Concept | **Handling conflicts.** Parallel results can disagree or collide and must be settled |
| Use it when | Several workers change or judge the same thing |
| Case study | Two API proposals that do not fit together |
| Core parts | Isolated work, conflict detection, a decision, regression tests. *Optional:* automatic merge, origin of each part, rollback |

**Reconciling results.** Three kinds of conflict: *textual* (merge conflict), *semantic* (both build, but the behaviour
clashes) and *factual*. Settle them with tests, the quality of the evidence or a named person, never by which side sounds
more confident.

**Steps.** Find collisions **before** merging → compare the evidence → decide → write down the decision and the reason → run the shared
tests again. Keep a way back in case the merge turns out wrong.

**Integration owner.** Name one person who merges the results and runs the shared tests again. More sessions also mean more review.

**Common traps:** a majority vote on facts without evidence; last writer wins; joining contradictory results together.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G5.3 (M03) | Reconcile conflicts with evidence and log the decision | Case where email and calendar give different times | Both results, the decision, the reason | CDL-23, 36 |

**Artifact required by the roadmap:** Conflict log, integration tests (CDL-23, 36)

### G5 module check

**Module passed when (gate criteria):** the merged result passes the shared tests and the quality gain justifies the cost. If your measurements
show that it does not, report exactly that and keep the simpler option as the default.

**Evaluation gateway**

| Control | Rule |
|---|---|
| Infinite-loop guard | Caps on the number of workers and on depth, in code; a worker cannot delegate back; each worker has its own turn and time limit |
| Hallucination guard | Every finding comes with evidence; claims without it are rejected; contradictions are shown, not smoothed over |
| Max-retries policy | A failed worker once, with a better brief, then report it; a retry must not repeat a side effect |
| Senior AI architect key point | Parallel work multiplies cost and review. Use it only for independent work, with one responsible owner |

---

## G6. Orchestrator (6 items)

### O01 - Routing and worker orchestration

| In brief | |
|---|---|
| Concept | **Coordination patterns.** Routing follows known paths; an orchestrator splits work as it goes |
| Use it when | Complex tasks that differ from request to request |
| Case study | Sorting an incident across several subsystems |
| Core parts | Routing or delegation, coordinator, workers, combining, validation. *Optional:* workers created on demand, routing by a model, fallback |

**Routing and orchestrators.** Known kinds of work → routing. Work that must be split differently for each request →
orchestrator-workers. Always try routing first.

**Six coordination patterns** (Anthropic, *Building Effective Agents*)

| Pattern | Main idea | In this project |
|---|---|---|
| Prompt chaining | Steps in a row, with gates | Daily Brief |
| Routing | Classify, then choose a path | Router |
| Parallelization | Split the work (sectioning) or vote (voting) | Reading Gmail and Calendar at the same time |
| Orchestrator-workers | A coordinator splits the work itself | Email Worker, Calendar Worker |
| Evaluator-optimizer | One writes, one scores | Scoring and revising the brief |
| Autonomous agent | Chooses steps from tool results | Meeting investigation |

**What an orchestrator does.** Plans → gives work to workers with their own context → collects → combines → validates. It is worth its
cost only when the subtasks cannot be known in advance.

**Level of effort.** Put it in the rules: simple work uses one worker, only complex work uses more, and there is always a hard cap.

**Common traps:** an orchestrator for a fixed process; a coordinator that redoes the workers' work; workers that start more workers without a depth limit.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G6.1 (O01) | Choose routing or orchestrator-workers, with a written reason | Router first, orchestrator only for complex cases | ADR 0003, delegation log | CDL-14, 23 |

**Artifact required by the roadmap:** Architecture, coordinator trace (CDL-14, 23)

### O02 - Retries and budgets

| In brief | |
|---|---|
| Concept | **Operational limits.** Work must stop or recover safely |
| Use it when | Tools are unreliable or runs are expensive |
| Case study | A scanning worker that times out |
| Core parts | Limits on time, steps and parallel work; failure detection; escalation. *Optional:* cost cap, circuit breaker, recovery from a checkpoint |

**Budget.** Five dimensions: time, steps, tokens, cost, branches. Shared by all workers. When it runs out, return the best
result so far with a status.

**Retries.** First decide which kind of error it is: only transient errors are retried, with growing waits (backoff), a random part
(jitter) and the server's `retry-after`. A side effect is retried only with an idempotency key. See the
[retry decision table](#principles-shared-by-every-module).

**Circuit breaker.** *Closed* is normal → repeated failures *open* it and calls are blocked at once → after a while it is
*half-open* and lets one call through as a test.

**Partial failure.** When a worker fails, still return the rest, **name** the missing part and set the status `PARTIAL`.

**Common traps:** a budget per worker but no shared one; sending the same request again after a validation error; retries inside retries.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G6.2 (O02) | All five budgets, with fallbacks | One shared budget object | Config, log of a tool failure, test that each budget runs out | CDL-15, 25 |
| G6.4 | Graceful degradation when a worker fails | Make the Calendar Worker time out on purpose | `PARTIAL` result that names the failed source | CDL-23, 25 |
| G6.5 | Fan-out with a concurrency cap, **per-worker** timeout and step cap; compact summaries; failed subtasks named | Semaphore, separate limits per worker | Config, test for each limit | CDL-22, 23 |

**Artifact required by the roadmap:** Config, failure trace (CDL-15, 25)

### O03 - Evaluator and aggregation

| In brief | |
|---|---|
| Concept | **Combining results.** Worker results are combined and then checked |
| Use it when | Several views must become one answer |
| Case study | One release recommendation from several reviews |
| Core parts | Worker output, combining step, rubric, limited revision. *Optional:* independent evaluator, confidence scores, baseline |

**Evaluator-optimizer.** Score with a weighted rubric → revise → score again. Stop at the threshold, at the round cap or when
nothing improves. Return the **best** version, not the last. The evaluator uses another model or prompt than the generator and
must be calibrated against human ratings.

**Order of checks.** Tests, schema and format first; a model's judgement second. Every score needs a reason that says what to fix.

**Synthesis.** Use only claims that appear in worker output and can be traced to evidence. Label low-confidence results; do not
present them as certain.

**Common traps:** an evaluator that sees the generator's reasoning; scores without reasons; a revision loop without a cap.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G6.3 (O03) | Rubric-based evaluator with a bounded revision loop | Rubric: grounded, complete, right format | Rubric, one result before and after | CDL-32 |
| G6.6 | Calibrate the evaluator against **30–50 human ratings**; different model or prompt; return the best version | Rate 30–50 made-up briefs by hand, then compare | Ratings file, agreement rate, test that the best version is chosen | CDL-38 |

> G6.6 takes real human time. A person must give the ratings; never let a model create them and label them as human.

**Artifact required by the roadmap:** Rubric, trace before and after (CDL-32)

### G6 module check

**Module passed when (gate criteria):** the orchestrated system beats the simpler option within the same budget, and falls back correctly when
failures are injected.

**Evaluation gateway**

| Control | Rule |
|---|---|
| Infinite-loop guard | One budget shared by all workers; at most 3 evaluation rounds, and stop when nothing improves; an orchestrator cannot start itself; the circuit breaker opens after repeated failures |
| Hallucination guard | The summary uses only claims found in worker output; an independent evaluator checks the facts; weak results are labelled |
| Max-retries policy | One owner per call path; at most 10–20% extra calls per run; when the budget is used up, return the best result with a status |
| Senior AI architect key point | An orchestrator is a distributed system: plan for partial failure, overload and tracing first |

---

## G7. Workflow (4 items)

### W01 - Prompt chaining and routing

| In brief | |
|---|---|
| Concept | **Fixed order of execution.** A workflow follows stages that are set in code |
| Use it when | A business process that repeats |
| Case study | Classify a ticket, then create its tests |
| Core parts | Stages, input and output contracts, transitions, checks, error path. *Optional:* human review, triggers, retries, monitoring |

**Chained steps.** One job per step, with an input and output contract. Gates between the steps; bad output stops the run at once.

**When to choose a workflow.** When the steps are known in advance. It is cheaper, faster and easier to test than an agent. Cache the
prompt prefix that repeats between steps.

**Router.** Three kinds: rules (fastest), embeddings, a small model. It has a confidence threshold and **always an "unsure"
branch**. Example from the course: below 0.7, hand over to a person or use a safe default.

**Common traps:** chains without checks between steps; a router without a default branch; hidden state passed between steps.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G7.1 (W01) | Chained or routed workflow with gate checks and an escalate route | Daily Brief; low confidence asks the user | Log of a stop in a middle step, test of the unsure branch | CDL-14, 16 |

**Artifact required by the roadmap:** Workflow diagram, test log (CDL-14, 16)

### W02 - Parallel and evaluator workflows

| In brief | |
|---|---|
| Concept | **Combining patterns.** Independent branches and feedback improve the result |
| Use it when | Parallel analysis, or a draft that needs improving |
| Case study | Test review and security review in parallel |
| Core parts | Independent branches, split and join, rubric, stop rule. *Optional:* special workers, score thresholds, comparison with a baseline |

**Parallel work.** *Sectioning:* split different tasks. *Voting:* run the same task several times. Combine by merging, ranking,
voting or judging; reconcile the results instead of only joining them. Each branch has its own timeout.

**Limits of voting.** It reduces random errors, not systematic ones. To make it useful, vary the prompt or model instead of
repeating the same call.

**Common traps:** parallel branches that write the same data; voting with samples that share the same bias; one slow branch that blocks the rest.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G7.2 (W02) | Parallel or evaluator workflow, with quality vs cost measured | Read Gmail and Calendar in parallel | Rubric, merged result, table of quality and cost | CDL-22, 32 |

**Artifact required by the roadmap:** Trace, comparison report (CDL-22, 32)

### W03 - Shipped GenAI solution

| In brief | |
|---|---|
| Concept | **Delivery from end to end.** A running solution that meets a real user need |
| Use it when | You show that you can deliver at L3a |
| Case study | A release-notes assistant |
| Core parts | User problem, model and tools, tests, deployment, demonstration. *Optional:* monitoring, runbook, security review, user feedback |

**Production readiness.** Evaluation set, latency and cost targets, monitoring, runbook, kill switch, rollback, pinned model
versions, security review, a feedback channel and an owner. The graph has no cycles, or every cycle has a counter.

**Before a model upgrade.** Fix the model version, run the whole evaluation set on the new one, compare, and only then switch. Keep the
old version ready for a rollback.

**What is left when AI is off?** A kill switch needs a fallback without AI, for example still showing the plain email and
calendar lists.

**Dead-letter queue.** Items that fail too often are set aside for a person instead of being retried forever. This project has
no queue (constitution), so a failed run stays as `FAILED` and is only rerun by hand.

**Non-functional requirements to mention in the demo:** latency, cost per task, availability, where the data is stored (data residency).

**Common traps:** floating model names instead of fixed versions; no evaluation set at launch; no off switch; more architecture than the problem needs.

**DoD**

| Item | Requirement | In this project | Evidence | Ticket |
|---|---|---|---|---|
| G7.3 (W03) | End-to-end solution with tests, owner, kill switch and rollback | Config variable that stops all model calls; return to the previous prompt version | Log of a real switch-off and rollback, runbook | CDL-27, 35 |
| G7.4 (W04) | Operate on the approved stack with secret management, tracing and cost reporting | Secrets in environment variables; total cost per run and per day | Cost report, redacted sample trace | CDL-35 |

> W04 has no guide page. The mentor must confirm what the "approved stack" is, above all whether OpenRouter is allowed.

**Artifact required by the roadmap:** Repository, architecture, deployment evidence, feedback after the demo (CDL-27, 28, 35)

### G7 module check

**Module passed when (gate criteria):** it passes a production readiness review: evaluation set, latency and cost targets, monitoring, runbook,
kill switch, pinned model versions and security review.

**Evaluation gateway**

| Control | Rule |
|---|---|
| Infinite-loop guard | No cycles, or a counter on every cycle; a time limit for the whole run; items over the limit are set aside |
| Hallucination guard | Each stage checks its input and output; stages based on sources need citations; people review samples, and quality is watched over time |
| Max-retries policy | Per stage, transient errors only, at most 3; rerunning a whole run is done by hand and must be safe to repeat |
| Senior AI architect key point | Prefer a predictable workflow when the path is known. Reliability, cost and easy operation are product features |

---

## G8. Harness (5 items)

This module mostly tests whether you can **explain things in your own words**. Practise out loud.

### Harness basics

**Definition.** A harness is the program around the model: it sends prompts, offers tools, checks and runs them, returns
results, loads skills, enforces limits and records traces. The model decides *what to do next*; the harness decides *how it
runs and whether it is allowed*.

**Eight parts**

| Part | What it does | Basic example |
|---|---|---|
| Loop controller | Calls the model, reads the stop reason, decides whether to go on | Stop on `end_turn` |
| Tool registry and executor | Lists tools, checks arguments, runs them, returns results | `gmail_search_messages` |
| Context manager | Builds each request; trims or compacts when full | Drops old results, keeps the plan |
| Skill loader | Shows descriptions, loads `SKILL.md` when chosen | Loads `morning-brief` only for a daily brief |
| Permissions and hooks | Allows, asks or denies; fixed checks around tools | Read: allow. Create an event: ask |
| Limits | Turns, time, tokens, cost, repeated calls | Stop after 20 turns |
| State and memory | Saves plan, progress and facts outside the conversation | A step table in the database |
| Tracer | Records model calls, tool calls, decisions, limits hit | One trace ID per run |

**Two kinds.** An *agent harness* runs the agent for real work. An *evaluation harness* runs it many times on a case set and scores it.

**Easy ways to say it**
- It is like a tester's *test harness*: the driver, stubs, runner and reporter around the thing under test. The model is the
  brain; the harness is the body and the safety rails.
- A skill is a recipe and the harness is the kitchen. Without the equipment, the recipe is useless.
- The same model in another harness is another agent. If a tool is not in the list, the agent cannot use it: that is the first safety boundary.

### H01 - Agent harness basics

| In brief | |
|---|---|
| Concept | **The runtime around the model.** The program that calls the model in a loop, runs its tools and controls context, permissions, limits and logs |
| Use it when | The model must use tools, follow a skill or work in several steps |
| Case study | Claude Code for coding; a Python loop with Jira and Splunk tools for bug triage |
| Core parts | Loop controller, tool executor, context builder, limits, trace. *Optional:* skill loader, hooks, memory, subagents, approval screen |

**One round.** The harness sends the request → the model answers with text or a tool call → the harness checks and runs the tool →
it adds the **real** result → repeat until done or a limit is hit. The model only proposes.

**What to remember.** Limits and permissions live in harness code, not in the prompt. Most of the reliability comes from the
harness. Every run should be replayable from its trace.

**Build or reuse** (a frame for the ADR; check the official documentation before deciding)

| Criterion | Own Java harness | Claude Agent SDK | LangGraph |
|---|---|---|---|
| Persistence | Built by us on PostgreSQL | Can resume a conversation session; does not recover side effects by itself | Checkpoint at every graph step |
| Approvals | Built by us, bound to the exact action | Permissions and hooks included | Pauses the graph for a person |
| Tracing | Built by us, full control over redaction | Hooks and events to record | Needs an observability tool |
| Sandbox | Built by us; little need, because no shell runs | Important, because it has file and shell tools | Up to you |
| Trade-off | We must write and test the loop | No Java version | No official Java version |

**Why build our own?** The roadmap says to start with a ready-made harness and build one only for control that it cannot give.
ADR 0004 therefore has to state the reason, for example the Java backend and approvals bound to each action.

**Common traps:** taking the model's words for a real tool result; adding every tool "just in case"; a loop without a turn limit.

**DoD**

| Item | Requirement | Preparation | Ticket |
|---|---|---|---|
| G8.5 | Compare a home-made loop with a framework by persistence, approvals, tracing and sandbox | Add the table above to [ADR 0004](../adr/0004-custom-java-harness.md), which has no comparison yet | CDL-15 |

**Artifact required by the roadmap:** Labelled harness diagram, config, one full trace (CDL-15)

### H02 - Running skills inside a harness

| In brief | |
|---|---|
| Concept | **How a skill comes alive.** A skill is passive files; the harness finds it, loads it and gives it tools |
| Use it when | A team procedure should work for every agent in the harness |
| Case study | `test-case-design` works in Claude Code because it can read files and run scripts there |
| Core parts | Discovery, description in context, loading on demand, the needed tools. *Optional:* slash command, tools approved per skill, plugins |

**A skill inside a harness.** Scan the folders → put names and descriptions in the context → the model chooses → the harness
loads `SKILL.md` → the model reads files or runs scripts through the harness's tools. In a harness without a shell, a skill's
scripts cannot run.

**What a skill needs from its harness.** Discovery, its description in the context, loading on demand, and every tool that its steps
use. Its permissions are never wider than the harness policy. Test the skill in the harness where it will really run.

**When a skill goes wrong, read the log in this order:** was it found → was it chosen → was it loaded → are the tools it needs available.

**Common traps:** loading all skill bodies at startup; assuming that a skill behaves the same in every harness; a skill that needs a tool the harness does not have.

**DoD:** G8.1 to G8.4 cover both H01 and H02; see below.

**Artifact required by the roadmap:** Skill folder, log of found → loaded → script run, list of tools the skill needs (CDL-13, 32)

### DoD items shared by H01 and H02

**DoD**

| Item | Requirement | Preparation | Ticket |
|---|---|---|---|
| G8.1 | Concept: name the concepts of H01 and H02 | H01: the runtime around the model. H02: how a skill works inside a harness | CDL-15 |
| G8.2 | Definition: a harness, and how it discovers, loads and runs a skill, in your own words | Diagram of this project's harness; log of found, chosen, loaded | CDL-13, 15 |
| G8.3 | Situation to apply: when a harness is needed and when to package a skill | Needed for tools and several steps, not for one prompt with one answer. Package a skill when a procedure repeats | – |
| G8.4 | Case study: walk through H01 and H02 and what the harness controls | H01: Claude Code, and a Python loop for bug triage. H02: a test-design skill that must read files and run scripts | – |

**Useful evidence:** the diagram, a permission config you tried, a skill loading log. The repository already has a hook that
blocks reading `.env` files, which shows permissions in a ready-made harness.

---

## G9. RAG (6 items)

### RAG basics

**Definition.** RAG is a **process**: retrieve → augment the prompt → generate an answer with citations. The document store is
only a store. Sending every document in the prompt is not RAG.

**Why it is needed.** A model does not know your private or recent documents and may guess. RAG is an *open-book exam* instead of an
answer from memory, and a reader can check every source.

**Files must be prepared first.** Convert to text, split into chunks, and keep the source (file, page or section) with each chunk.

**Keep mandatory rules out of RAG.** Retrieval can miss. Rules that always apply belong in the system prompt, a skill or code.

**Vocabulary**

| Term | Meaning |
|---|---|
| Corpus | The approved documents that the system may search |
| Chunk | A small piece of a document with its source ID |
| Embedding | Numbers that represent meaning, used to find similar text |
| Index | The searchable store: by meaning (vector) or by keyword |
| Retriever, top-k | The search component; the number of chunks returned |
| Reranker | Optional step that reorders the chunks |
| Augmented prompt | The question plus the chunks that were found |
| Grounding | Answer only from the chunks found, and say which one |
| Abstain | Say "not found" instead of guessing |

**Classic and agentic.** *Classic:* code always searches once; good for predictable questions. *Agentic:* search is a tool, and
the agent can search again; good for multi-step questions. Agentic RAG needs a stop rule: ≥2 sources per sub-question, or the
search budget is used up.

**Three ways to use RAG in skills and agents**
1. *Skill, few documents:* put the files in `references/`; `SKILL.md` says which file answers which question.
2. *Skill, many documents:* a search script in `scripts/` prints the best chunks with their IDs.
3. *Agent:* a search tool returns `{id, text}` and the agent decides when to call it. **This project** uses way 3 (CDL-30).

> Since 2026-12-23, [ADR 0008](../adr/0008-small-document-rag.md) replaces ADR 0005, and constitution 2.1.0 allows a small RAG.

### R01 - Retrieval pipeline

| In brief | |
|---|---|
| Concept | **Grounded generation.** Evidence that was retrieved is added to the model's context |
| Use it when | Questions that need private or changing knowledge |
| Case study | A knowledge assistant for new joiners |
| Core parts | Approved documents, reading in, chunking, index, retrieval, citations. *Optional:* hybrid search, reranking, cache, freshness check |

**Pipeline.** Read and clean → chunk → index → retrieve → rerank (optional) → assemble the context → answer. Each step has its
own metric, so you can see what broke.

**Corpus manifest.** A table of all documents: ID, title, version, date, owner, who may see it.

**Chunking.** Start with about 400 tokens and 10% overlap, split at headings, then try 200/400/800 and choose by recall@5. Each
chunk keeps its id, document, title, section path, update date and access rights.

**Contextual enrichment.** Before indexing, add a sentence that says which document and section a chunk comes from. Together with
hybrid search and reranking, this clearly reduces missed results.

**Search.** *Keyword (BM25)* is strong for error codes and names. *Vector* is strong for different wording. *Hybrid* uses RRF:
add 1 / (60 + rank) from each list. Fetch 20–50 candidates and give the model 3–8 chunks.

**Optional extras.** Filters on metadata such as project or date, a cache, and a check for documents that are out of date.

**Access control.** Filter **during** the search, not afterwards and not through the prompt.

**Grounded prompt.** Chunks have an id, title and date. They go in the user turn, because they are untrusted data. Answer only
from the sources, and use one exact "not found" sentence so it can be measured. When sources conflict, say so and prefer the
most recent.

**Long context or retrieval.** Few documents that must be read in full → long context. A large or growing collection, a need for
speed, or untrusted sources → retrieval, because more text gives injection more places to hide.

**Common traps:** cutting through tables or code; chunks without IDs; dozens of chunks in the prompt.

**DoD**

| Item | Requirement | Preparation or work | Evidence | Ticket |
|---|---|---|---|---|
| G9.5 | Grounded RAG prompt: id, title and date; quote first; not-found sentence; prefer the most recent; retrieved text in the user turn | Made-up documents with two conflicting versions | Prompt, conflict test, unanswerable test | CDL-30 |
| G9.6 | Choose long context or retrieval with reasons; a stop rule for agentic RAG | State corpus size, latency and injection surface | ADR, stop-rule test | CDL-30 |

**Artifact required by the roadmap:** Corpus manifest, trace with citations (CDL-30)

### R02 - Groundedness evaluation

| In brief | |
|---|---|
| Concept | **Quality of retrieval and answers.** Retrieval and the final answer are measured separately |
| Use it when | Before a knowledge assistant is released |
| Case study | The assistant abstains when no policy covers the question |
| Core parts | Labelled questions, retrieval check, check of answer and citations. *Optional:* automatic evaluation, judge model, abstention score |

**Evaluate the two parts separately.** *Retrieval:* recall@k, precision@k, MRR. *Answer:* groundedness, relevance, citation
accuracy, and correct abstention on unanswerable questions. A [3] proves nothing by itself: check that source 3 really says it.

An answer cannot be better than what was found, so fix retrieval before the prompt.

**What the question set needs.** Each question has its expected chunks and answer. Include questions with **no answer** in the
documents and documents that mislead or contradict each other. Allow "not found in the sources" explicitly: a model that may not
abstain invents more. Measure the abstention rate too.

**Common traps:** measuring only the final result; a judge that cannot see the sources; believing an answer because it is fluent.

**DoD:** G9.1 to G9.4 cover both R01 and R02; see below.

**Artifact required by the roadmap:** Question set, evaluation report (CDL-30)

### DoD items shared by R01 and R02

**DoD**

| Item | Requirement | Preparation or work | Evidence | Ticket |
|---|---|---|---|---|
| G9.1 | Concept: name the concepts of R01 and R02 | R01: answers grounded in sources. R02: RAG evaluation | Spoken answer | – |
| G9.2 | Definition: RAG as a process, and how it is evaluated | Practise saying it in 1 minute | Spoken answer | – |
| G9.3 | Situation to apply: when RAG is needed, classic or agentic | Gmail and Calendar use direct API calls; RAG is for made-up project documents | A section in an ADR | CDL-30 |
| G9.4 | Case study: walk through R01 and R02, and the role of retrieval and citations | R01: assistant for new joiners. R02: abstains when the policy does not exist | Spoken answer, 3 answers with sources | CDL-30 |

---

## Principles shared by every module

These come back in every module and are likely interview questions.

**Six principles**

1. **Simple first.** One call → workflow → agent → multi-agent. Move up only when measurements show it is worth it.
2. **The model proposes, code decides.** Code validates, limits, authorizes and decides when to stop.
3. **Write the evaluation before the feature.** Every real failure becomes a test case.
4. **Fail visibly.** Return a specific status; never guess.
5. **Defence in depth.** Prompts, schemas, permissions, hooks, sandboxes and reviewers each catch different failures.
6. **Report four things together:** quality, cost, latency and risk.

**Gateway: defaults to start from** (adjust them to your own measurements)

| Control | Default | Evidence |
|---|---|---|
| Loops | 20–50 turns, plus caps on tokens, cost and time; stop at 3 identical calls or A→B→A; evaluator at most 3 rounds; subagents 1–2 levels deep, at most 3–5 branches | Config, a trace that hits each limit and ends with a status, an alert rule |
| Hallucination | A source for every claim; ≥10% unanswerable cases; 100% of tool calls checked by schema; tests or lookups before a model's opinion | Groundedness score, abstention rate, count of invented tools, log of failed checks |
| Retries | API 3, tool 2, output correction 1–2, new plan 1; at most 10–20% extra calls; circuit breaker; idempotency key for side effects | Policy table, failure-injection test, no repeated side effect in the logs |
| Cost and latency | Caps per run and per day; prompt caching; a smaller model for routing and grading where the evaluation allows it | Cost per task against the baseline |
| Safety | Least privilege; write, delete, deploy, send: `ASK` or `DENY` by default; remove one part of the lethal trifecta | Approval log, denial log, injection test matrix |
| Observability | 100% of runs traced during development, samples in production; each model call has its prompt version and model | Sample trace, failure table, one root-cause analysis |

> This project is stricter in some places: the [constitution](../../.specify/memory/constitution.md) allows only **1** output
> correction, at most **2 workers** and depth **1**. Follow the constitution, and say that this is a deliberate choice.

**Retry decision table** (worth learning by heart)

| Error type | Retry? | What to do |
|---|---|---|
| Transient: 429, 529, 5xx, timeout | Yes, bounded | Backoff + jitter, honour `retry-after`; when retries run out, use the fallback |
| Output fails the schema, truncated JSON | 1–2 times, with **changed input** | Send the validation error along; if it still fails, report the failure |
| Business error: not found, conflict | No blind retry | Return `is_error` with the reason, so the agent can change direction |
| Permanent or security: 400, 401, 403, refusal | Never | Stop, log, tell a person |
| Side effect: send, create, pay | Only with an idempotency key | Check the current state first |

Only **one layer** per call path owns the retries. Three layers that each try 3 times make 27 calls.

**Formulas to remember**

| Name | Formula | Meaning |
|---|---|---|
| Precision | TP / (TP + FP) | Of all the times it fired, how many were right |
| Recall | TP / (TP + FN) | Of all the times it should fire, how many it caught |
| pass@k | 1 − (1 − p)^k | Right **at least once** in k runs. With p = 0.9 and k = 3: 99.9% |
| pass^k | p^k | Right in **all** k runs. With p = 0.9 and k = 3: 72.9% |
| recall@k | relevant chunks in the top k / all relevant chunks | Did retrieval find enough |
| MRR | mean of 1 / rank of the first relevant chunk | Is the relevant chunk near the top |

These pass@k and pass^k formulas assume independent runs. For a report, repeat the runs and count.

---

## Architecture map

The nine modules are **not** a pipeline that every request goes through. They form three groups, combined as the problem needs.

| Group | Modules | Role | In this project |
|---|---|---|---|
| Building blocks | Prompting, Skill, Tool/MCP, RAG | Instructions, procedures, capabilities, evidence | Versioned prompts, `morning-brief`, MCP server, made-up documents |
| Runtime patterns | Workflow, Agent, Multi-agent, Orchestrator | How the work gets done | Daily Brief, meeting investigation, two workers with a coordinator |
| Infrastructure | Harness | Surrounds **every** pattern; it is not a step | Java harness |

**Who is responsible for what**

| Layer | Its job | Responsible role | What it hands over |
|---|---|---|---|
| Prompting | Goal, context, limits, output contract | Prompt designer | Prompt version and output contract |
| Skill | Reusable procedure with scripts and references | Skill author | `SKILL.md`, scripts, references |
| Tool / MCP | Checked and authorized operations on other systems | Tool developer | Result or `is_error` |
| RAG | Finds the relevant chunks | Retrieval engineer | Chunks with their sources |
| Agent | Chooses actions, uses tools, stops safely | Agent engineer | Result and action trace |
| Multi-agent | Separate subtasks in parallel | Workers and integration owner | Independent results |
| Orchestrator | Plans, delegates, keeps the budget, recovers, combines | Coordinator | Work plan and combined result |
| Workflow | Fixed stages, gates and approvals | Application engineer | The finished business result |
| Harness | Runs the loop and tools, enforces limits, records traces | Platform engineer | A controlled run that can be replayed |

**Choosing a pattern**

| If the task… | Start with | Move up only when |
|---|---|---|
| Can be answered by one prompt | A single call | The procedure repeats: package it as a skill |
| Needs tools and the path is known | Workflow | It needs more gates or parallel stages |
| Needs tools and the path is unknown | One agent | The context overflows or there are independent subtasks: multi-agent |
| Has independent subtasks that can run in parallel | Multi-agent | Workers need coordination or conflicts must be settled: orchestrator |
| Needs planning, delegating and combining | Orchestrator | Stay here, but cap depth, branches and budget |
| Needs private or changing knowledge | RAG, as a tool inside any pattern above | The agent must improve its own query: agentic RAG |

**Pairs that are easy to confuse** (often asked)
- *Skill and tool:* a skill says **how to do it**; a tool **does it**.
- *Agent and workflow:* an agent chooses its next step; a workflow follows a path fixed in code.
- *Multi-agent and orchestrator:* the workers do the work; the orchestrator manages it.
- *RAG and system prompt:* RAG is for knowledge that only some questions need; rules that always apply belong in the prompt, a skill or code.

---

## Mock Project and Demo

**Three checkpoints**
1. **Topic agreed**, due 24/12: who uses it, the pain, input → AI → output, data and tools, where each of the 4 content groups is used, and a success metric with a number.
2. **Runs on a local machine:** a README that works from the start, a short video, and limits on loops, retries and permissions.
3. **Demo & Interview 1:1**, 15/01: live demo; explain why the design is what it is and where its limits are.

**What the demo should show**
- A success with citations.
- A failed source with the result `PARTIAL`.
- An email with an injection that has no effect.
- A write that waits for approval, and an action that gets `DENY`.
- A trace with stop reason, tokens and cost.
- A comparison of the simple option with multi-agent.

**Interview questions to practise**
1. Why is this a workflow and not an agent?
2. If you remove the protective prompt, which layer still stops the attack?
3. How much better is multi-agent, how much more does it cost, and is it worth it?
4. What happens if the process stops while it is creating a draft?
5. How do you know the evaluator can be trusted?
6. What is the biggest weakness today, and how would you fix it?

## Work order

All 64 DoD items have a ticket, except those that only need a spoken answer (G8.3, G8.4, G9.1, G9.2). Having a ticket **does
not mean the item is met**: each one still needs evidence and the mentor's confirmation.

| Sprint | Dates | Main work | Tickets |
|---|---|---|---|
| S1 | 23/12–27/12 | Project setup and Google sign-in (done), proposal, G1 slides, prompt v1, skill, router, evaluation set with holdout | CDL-7, 8, 40, 12, 13, 14, 20, 41 |
| S2 | 28/12–01/01 | Injection evaluation, simple chat page, Gmail, Calendar, MCP, harness, daily brief, permissions, citations, second skill | CDL-43, 42, 9, 10, 11, 15–19, 33 |
| S3 | 02/01–06/01 | Save and resume, draft approval, email → calendar event, memory, multi-agent, evaluator | CDL-31, 24, 29, 37, 21–23, 32 |
| S4 | 07/01–10/01 | RAG, parallel sessions, off switch and cost, UI, failure injection, extra measurements | CDL-30, 36, 35, 26, 27, 25, 34 |
| S5 | 11/01–12/01 | Document upload, human ratings, final evaluation | CDL-39, 38, 28 |
| – | 13/01–14/01 | Kept free: fixes, demo practice | |

- **CDL-38:** rate a few at a time from 07/01; do not leave it all to the last day.
- **If late, cut in this order:** CDL-39, the 08:00 schedule (part of CDL-27), CDL-29. No DoD item requires these three.

## Open questions for the mentor

1. How are points from 70 to 100 given? How does "Partly" count?
2. Which calendar dates are exam days D1–D15?
3. What are the team thresholds for trigger precision and recall, tool-selection accuracy and pass^k?
4. S02 and W04 are in the DoD but have no guide. What should be handed in, and how long may `SKILL.md` be?
5. Does OpenRouter count as the "approved stack" and as a "personal licence"?
6. Is our own Java harness accepted for the item about configuring a "ready-made harness" (H01), or do we also need a Claude Code configuration?

**Where the sources are incomplete or disagree**
- The v1.1 roadmap file links to "L2c Technical Baseline (3)" but has no content for it. S02 and W04 appear only in the checklist, without a description card.
- The roadmap file gives two orders for moving up. Architecture section: prompt → agent → multi-agent → orchestrator. Gateway section: one call → workflow → agent → multi-agent. We follow the gateway section, because it matches the constitution.
- Card T01 in the roadmap file also lists `any` and forcing a named tool. We still follow the DoD: only `auto` or `none`.
- The DoD refers to AG 04, 05, 13 and 18, but the library has no separate pages for them. There is only a short summary of each in the diagram on the AI Agents overview page; the matching parts above are based on it.
- Agents page 12 allows the evaluator up to 4 rounds; the DoD (G4.12) and the module page say 3. We follow 3.
- Agents page 03 lists `any` and forcing a named tool; the DoD and Prompt page 11 say that newer Claude models reject this. We follow the DoD.
- RAG page 15 recommends a temperature of 0–0.3; Prompt page 10 says that newer Claude models do not accept a temperature. Check the model in use.
- According to Prompt page 12, the API's native citations cannot be combined with structured output. The project needs JSON, so use evidence IDs and check them in code.
- The numbers in the library's case studies are illustrations. In reports, use only numbers you measured.
