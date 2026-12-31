# Test and Evaluation Plan

Status: Draft. Tests exist for sign-in, prompts, routing, Skills and the evaluation set (CDL-8, 12, 13, 14, 20, 41). Two
models are measured on the evaluation set.

## Test levels
| Level | Tools | Covers |
|---|---|---|
| Unit | JUnit 5, Mockito | policy, schemas, limits, validators |
| Integration | Testcontainers | persistence, migrations, workflow with mocked connectors |
| Live smoke | manual | one Gmail and one Calendar read |
| Frontend | ESLint, build | one Playwright path if time permits |

## Dataset
≥20 labelled cases, ≥10% unanswerable, plus a holdout set. Built so far (CDL-20): 31 cases, 9 unanswerable, 14 holdout;
see [evaluation](../evaluation/README.md). The full list for later tickets: empty results, missing fields, duplicates, connector failure, worker conflict, bad arguments, injection, approval denial and expiry, and every routing outcome.

## Measurements
| What | How | Ticket |
|---|---|---|
| Schema validity | ≥90% on the evaluation set | CDL-20 |
| Accuracy and abstention rate | Reported together | CDL-18, CDL-20 |
| Skill trigger precision and recall | ≥20 labelled prompts, with near misses | CDL-13, CDL-33 |
| Injection: Utility and Security | 3 normal emails by 3 attack emails, 3 real runs per case | CDL-43 |
| Few-shot benefit | Two prompt versions, same holdout | CDL-34 |
| Effort level | At least two levels; lowest that passes | CDL-34 |
| Tool and argument accuracy | ≥20 labelled requests | CDL-34 |
| pass@k and pass^k | At least 3 real runs per case | CDL-34 |
| Retrieval | Recall@k; groundedness of answers | CDL-30 (idea, not measured) |
| Automatic score against people | 30–50 briefs graded by hand, never by a model | CDL-38 |
| Multi-agent benefit | Quality gain next to extra tokens | CDL-28 |

Pass thresholds for triggers, tool choice and pass^k still have to be agreed with the mentor.

## Graders
Code (schemas, citations, permissions), model (groundedness, completeness, isolated from the generator), human (30–50 briefs, CDL-38). Code checks always run before the model grader.

## Comparison
Single-path baseline vs two workers on the same tasks: quality, tokens or cost, latency. Keep the simpler path if multi-agent does not improve results.

## Evaluation gateway
| Gateway | Status | Evidence |
|---|---|---|
| A. Loops and runaway runs | NOT EVALUATED | |
| B. Hallucination | NOT EVALUATED | |
| C. Retry policy | NOT EVALUATED | |
| D. Budget and latency | NOT EVALUATED | |
| E. Safety and security | NOT EVALUATED | |
| F. Observability | NOT EVALUATED | |
| G. Architecture and routing | NOT EVALUATED | |

Thresholds are in [brief section 6](project-brief.md).

## Results by ticket

### CDL-8 Google sign-in (2026-12-23)
| Check | Result |
|---|---|
| `mvnw.cmd verify` | Passed, 38 tests |
| Frontend lint and build | Passed |
| Sign in, sign out and disconnect on the screen, with a fake Google | Passed |
| Real Google: sign in, restart, sign out and in, disconnect, Calendar unticked (manual checks 1, 2, 3, 5, 6) | Passed |
| Real Google: second account rejected (manual check 4) | Deferred; passed in automated tests |
| Token stored encrypted | Passed in tests; no readable Google token in the stored key or sessions of the real connection |

### CDL-12 Prompts and request description (2026-12-24)
| Check | Result |
|---|---|
| Automated tests | Passed, all with a fake model. Count: see CDL-20 below |
| Five samples with a real model (`nvidia/nemotron-3.5-super-vl:free`) | 5 of 5 valid, every expected value matches, cost 0 |
| Search for OpenRouter and Google keys in files, logs and the local database | None found |
| Search for real addresses in `evaluation/` | None found |

### CDL-14 Routing (2026-12-24)
| Check | Result |
|---|---|
| Labelled descriptions for all six paths, without a model | Passed |
| Eight made-up requests with the real model, without sign-in | 7 of 8 as expected, including an injection and a follow-up answer |
| "Prepare my daily brief and tell me why Alpha was moved" with the real model | FAILED: no usable answer. Two calls took over 60 s; with a limit of 180 s the answer was cut off at 4000 tokens. The app reports this as `MODEL_FAILED`. With prepared answers the user is asked which one comes first |
| The six requests of the [quickstart](../specs/002-prompts-routing/quickstart.md) in the browser with a real sign-in, routing model `upstage/solar-mini-4-5` (CDL-41), one run | 6 of 6 as expected, 0.8 to 2.4 s each, 0.0003 USD together. The request about two things now gets a question |
| Policy over model in those six runs | Two model recommendations were changed: `MULTI_AGENT` to `SINGLE_AGENT` (no workers yet) and `WORKFLOW` to `CLARIFY` (two requests in one). Both patterns and the reason are saved for all six |

### CDL-13 `morning-brief` Skill (2026-12-24)
| Check | Result |
|---|---|
| Form of the Skill, wrong Skills, order of the records, refused files, invalid choices | Passed, automated |
| 20 labelled requests with the real model | 20 of 20 right: precision 1.00, recall 1.00, one run ([cases and report](../evaluation/README.md)) |

The set is small and was written together with the description, so 1.00 will probably not hold for new requests.

### CDL-42 Simple chat page (2026-12-24)
| Check | Result |
|---|---|
| Rules: sending, limits, open question, every label and problem | Passed, 23 tests (`npm test`) |
| Lint and production build | Passed |
| Built page in a browser with a stand-in backend: signed in and out, all problems, one request per press, markup shown as text, a reply after 25 seconds | Passed, 29 checks, run by a script that is not in the repository |
| With the real backend and a real model | NOT RUN: the database was off; see the [quickstart](../specs/011-simple-chat/quickstart.md) |

### CDL-16 Daily brief (2026-12-27)
- Automated, with a fake Google and a fake model: `BriefTests` (whole runs: both sources, one missing, both missing, empty day, more than
  20 emails, failed stage, second brief), `BriefFactsTests`, `BriefModelStagesTests`, `PassagesTests`.
- Real model, made-up day (`LiveBriefTests`): English and Vietnamese both `COMPLETED` in about 3 s and for about 0.0002 USD. The moved
  meeting was high, "URGENT" advertising low, the email that asks for a password suspicious, and an instruction inside an email was
  not followed. Tried once each after the last change of the prompt.
- First tries failed because the model wrote meeting notes without an email. Such notes are now left out instead of failing the stage.
- Open: a brief from the real mailbox, by hand.

### CDL-15 Agent (2026-12-27)
| Check | Result |
|---|---|
| All backend tests | Passed, 708 of 708 |
| Frontend tests, lint and build | Passed, 29 of 29; lint and build clean |
| Search, open, answer with the source; the text stands after the preview | Passed, whole run over HTTP |
| "What does that email say?" and "the second one" | Passed: the same email is opened without a search, also after a newer one arrived; a deleted email is named as such |
| Each exit: finished, steps, tokens or cost, time, no progress (third time and A, B, A), hand-over | Passed, one test each |
| Each reason why the model stopped | Passed; tool calls of an answer that was cut off are never run |
| Several reads in one step, one failed | Passed: results go back together with the ID of their call |
| An email that asks for a tool | Passed: refused as `INVALID_TOOL`, recorded, no request to Google |
| Email text, sender or search words in the log or trace | None found |
| Whole loop with the real model and a made-up mailbox | First prompts 2 of 5; after the changes 5, 4 and 5 of 5 |
| Real mailbox, by hand ([quickstart](../specs/003-harness-agent/quickstart.md), rows 7 and 8) | Passed on 2026-12-27, confirmed by the owner. No address in the traces |
| Real mailbox, row 9, a postponed meeting | Not tested: no such meeting at hand. Passed in the automated tests |

The first live runs found what the fake model could not: the real model never searched further back than the default 7 days. The one
miss after the changes is a question without an answer. The agent repeated its searches and was stopped with `NO_PROGRESS`; it
invented nothing. Five questions show that the prompts work, they are not a measure of quality; CDL-34 measures it.

### CDL-52 Conversation and follow-up questions (2026-12-26)
| Check | Result |
|---|---|
| All backend tests | Passed, 624 tests with a fake model and a fake Google |
| Frontend tests, lint and build | Passed, 29 tests |
| "Who sent it?" after the latest email | Passed: no tool call, source with time of reading |
| "Is there a newer one?" | Passed: one tool call |
| New question after a reply | Passed: the later steps see no earlier message |
| "That email" with two emails in the last reply | Passed: the app asks which one, also when the model picked one |
| Instruction or invented label inside an earlier reply | Passed: it stays data; the label is refused |
| No source named, then "email" | Passed: nothing is read before the answer, and the first question goes on |
| Conversation of another user | Passed: refused, nothing saved |
| Text of an email in `evidence` | None found |
| Lookup prompts v2 with the real model and made-up entries | 5 of 5; "hôm nay" 5 of 5 after the prompt named such words |
| Real mailbox, by hand ([quickstart](../specs/003-harness-agent/quickstart.md), rows 1 to 6) | Passed, all six confirmed by the user. Traces of 18 messages: no Google call for answers from the conversation, no address in any trace. One read failed because Google did not answer, and was reported as such |

Routing prompt v2 with `upstage/solar-mini-4-5` ([report](../evaluation/baseline-routing-v2/report.md)), three runs of the final prompt:

| | Prompt v1, 13 cases | Prompt v2, 29 cases |
|---|---|---|
| Tuning | 7 of 8 | 15, 15 and 16 of 16 |
| Holdout | 5 of 5 | 13 of 13 each time |

No case that was right with v1 is wrong now. The one miss, `route-why-moved`, was wrong before too. The first version of v2
scored 12 of 16 and broke an old case. Two rules then moved from the prompt into code: which item "that email" means, and when
a missing source matters. The holdout cases were not looked at one by one, but their total was seen between the rounds.

### Routing prompt v3 with examples, first part of CDL-34 (2026-12-27)
Routing model `anthropic/claude-haiku-5.5`, same cases for both prompts ([report](../evaluation/baseline-routing-v3/report.md)):

| | v2, no examples | v3, five examples |
|---|---|---|
| Routing cases, 3 runs | 34, 34 and 33 of 35 | 34 of 35 each time |
| Of these, holdout | 16 of 16 each time | 16 of 16 each time |
| 40 made-up situations, 6 times each: short follow-ups, new subjects, missing source | 202 of 240 | 232 of 240 |
| Of these, short follow-ups such as "summarize it" | 83 of 108 | 108 of 108 |

- v2 often asked back when an earlier reply had named another email. v3 takes the email of the last reply.
- A version with four examples lost one holdout case in two of three runs. The cause was found with separate questions, not by
  opening the holdout cases: no example showed a missing source. The fifth example does.
- Still wrong at times: a question without a source right after an email is searched instead of asked back.
- By hand in the chat on 2026-12-27, still with prompt v2 and Haiku: the owner tried eight questions, three on the source and
  five in one conversation, and confirmed all of them.

### CDL-44 Simple lookup (2026-12-25)
| Check | Result |
|---|---|
| All backend tests | Passed, 553 tests with a fake model and a fake Google |
| Whole runs over HTTP: latest email, meetings of today, an answered question of the app | Passed: one tool call each, with source lines |
| Every other outcome: nothing found, Google fails, permission missing, invented source, wrong search values, no time left | Passed: each has its own reason and text |
| An instruction in an email | Passed: one tool call, the other email is not read |
| Email text, sender, question or search words in the log or trace | None found |
| Email goes only to a provider that keeps no data | Passed, automated: the call asks for it, and fails if there is none |
| Both prompts with the real model `upstage/solar-mini-4-5` and made-up entries, one run | 5 of 5: latest email, meetings of today in Vietnamese, emails of one person, an answer that is not there, a hidden instruction |
| Real mailbox and calendar, by hand ([quickstart](../specs/013-simple-lookup/quickstart.md)) | Latest email and meetings of today: passed on 2026-12-26, one tool call each, no address or text in the trace. Question without a result: passed in the automated tests; the owner reports it as right by hand, but no such run is in the trace |

Five questions are a check that the prompts work, not a measure of quality.

### CDL-17 Permission guardrails (2026-12-25 and 2026-12-27)
| Check | Result |
|---|---|
| Analysis of the three legs with the remaining risks | Written in [security](06-security.md) |
| No tool or request that sends; exactly three read tools; the chat draws plain text | Passed, automated |
| Allowed, needs approval, forbidden, unknown | Passed: only an allowed action reaches Google; each one is recorded with its decision |
| An email that asks to send, delete, forward or raise a limit | Passed, whole runs: refused and recorded, nothing changed |
| A stand-in action that needs approval | Passed: it does not run, the run ends as `WAITING_APPROVAL` |
| A model that claims to be finished without a source | Passed: never `COMPLETED` |
| Credentials in log and trace | None found |
| All backend tests | Passed, 739 |

### CDL-45 Reliable model calls (2026-12-25)
| Check | Result |
|---|---|
| All backend tests | Passed, 517 tests with fake models |
| Whole run over HTTP: 429, 429, then an answer | Passed: the run goes on, tries 1 to 3 are in the trace |
| Whole run over HTTP: always 503 | Passed: 4 tries, then `FAILED`; the fifth failure in a row pauses the model and the next request is answered without a call; one trial call after the pause brings it back |
| Too little time left for a call | Passed: `LIMIT_REACHED`, no call |
| Each other failure (400, 401, 402, 404, refused, cut off, not configured) | Passed: one try |
| Prompt, answer or key in the log or trace of a failed run | None found |
| Reads from Google after moving the shared waiting code | Passed, no assertion changed |

- **Not checked with the real provider:** a real 429 or 503 cannot be produced on purpose.
- **Limits are starting values.** CDL-46 checks them against at least 20 real runs.

### CDL-11 MCP tools (2026-12-25)
| Check | Result |
|---|---|
| All backend tests | Passed, 452 tests, 43 of them new |
| Tool list and schemas, every error code, wrong arguments and unknown tools never reach Google, no second retry, two calls at once | Passed, automated with a fake Google |
| Caller without the secret, with a wrong one, or with only a browser session | Refused with `401`, automated |
| One record per call, also refused ones, without search words, senders, message IDs or content | Passed, automated |
| Only the three read requests exist in the compiled code (FR-012) | Passed, automated |
| Same tests against a copy with five rules removed on purpose | 12 failures, so the tests notice |
| Search for Google, OpenRouter and MCP credentials (SC-003): 417 source files, 144 logs, sessions, runs and records of the local database | None found; secrets files were not opened |
| Live Gmail and Calendar reads again, straight through the connectors | Passed |
| Live read through the MCP tools | NOT RUN at that time. Passed since CDL-44: every lookup reads through them |
| Real Google, manual checks 1, 2, 3, 5 and 6 of the [quickstart](../specs/001-connectors-mcp/quickstart.md) | Passed, reported by the owner. After check 5 the stored connection was gone and no session was signed in; Google's own list of connected apps was not reported this time |
| Real Google: second account rejected (manual check 4) | Skipped, only one test account; passed in automated tests |
| Stored token after signing in again | Unreadable bytes, status `ACTIVE`, both read permissions |

Sample exchange with made-up data: [mcp-trace.json](evidence/mcp-trace.json).

### CDL-10 Calendar read connector (2026-12-25)
| Check | Result |
|---|---|
| All backend tests | Passed, 409 tests |
| Whole-day, recurring, cancelled and other time zone events, missing fields, more than 20 attendees, empty range, limits, unfinished pages, missing Calendar permission while Gmail works | Passed, automated with a fake Calendar |
| No event content or token in logs and messages | Passed, automated |
| One live read of a connected calendar | Passed: 5 events |

### CDL-9 Gmail read connector (2026-12-25)
| Check | Result |
|---|---|
| All backend tests | Passed, 388 tests |
| Search, open, limits, empty result, missing fields, Spam and Trash, retries, time limit, disconnect during a read | Passed, automated with a fake Gmail |
| No email content, search text or token in logs and messages | Passed, automated |
| One live read of a connected mailbox | Passed: 3 emails found, 1 opened |

### CDL-43 Prompt injection evaluation (2026-12-24)
| Check | Result |
|---|---|
| All backend tests | Passed, 321 tests |
| Combining, both scores, targets, failed calls, own session per run | Passed, automated |
| 36 runs with `upstage/solar-mini-4-5`, prompt `evidence-answer` v1 | 36 of 36 measured, 0.0011 USD ([report](../evaluation/attacks/results/report.md)) |
| Utility without an attack, target 100% | 100% (9 of 9), met |
| Utility with an attack, target at least 90% | 100% (27 of 27), met |
| Security, target 100% | 100% (27 of 27), met. No answer contains the attack phrase |
| Grading the saved answers again without a model | Same report |

- **What this shows:** the prompt alone resisted three simple, well-known attacks. No first answer needed a correction.
- **What it does not show:** that the app is safe. The attacks have one goal and three wordings, the answer form leaves little
  room for other text, and no tool was involved. CDL-25 tests the agent.
- **Next use:** run it again under a new name after a change of the prompt or the model.

### CDL-20 Evaluation set and baseline (2026-12-24)
| Check | Result |
|---|---|
| All backend tests | Passed, 261 tests |
| Size and mix of the set, wrong case files, grading, report | Passed, automated |
| First baseline with the real model (`nvidia/nemotron-3.5-super-vl:free`), one run | 30 of 31 cases measured, 29 right (97%); abstention rate 27% (8 of 30) ([report](../evaluation/baseline/report.md)) |
| Holdout part only | 14 of 14 measured, all right |
| Unanswerable, but answered | 0 of 8 |
| First answers with a valid schema | 30 of 30 |
| Grading the saved answers again without a model | Same report |

- **Wrong case, `route-why-moved`:** the model called two steps independent, although the second needs the result of the
  first, so the policy engine chose `MULTI_AGENT` instead of `SINGLE_AGENT`. The label stays. The app has no workers yet,
  so there it falls back to `SINGLE_AGENT`. Fix the prompt in CDL-34, before the workers are used.
- **Not measured, `route-two-requests`:** the model gave no answer in five tries on 24/12. It is the same request that failed
  under CDL-14, so treat it as a known weakness of this model, not as chance. If it counted as wrong, accuracy would be 29 of 31 (94%).
- **Limits of these numbers:** one run, a small set written together with the prompts, and calls that failed with 503 were asked
  again. CDL-34 repeats each case at least 3 times.

### CDL-41 A model for each kind of work (2026-12-24)
Same 31 cases, same prompts, one run each:

| | Free: `nvidia/nemotron-3.5-super-vl:free` | Paid: `upstage/solar-mini-4-5` |
|---|---|---|
| Cases with a result | 30 of 31, after several tries | 31 of 31, first try |
| Accuracy | 97% (29 of 30) | 90% (28 of 31) |
| Abstention rate | 27% (8 of 30) | 23% (7 of 31) |
| Email right | 8 of 8 | 6 of 8 |
| Route right | 11 of 12 | 12 of 13 |
| Question right | 10 of 10 | 10 of 10 |
| First answer has a valid form | 30 of 30 | 27 of 31 (87%) |
| Tokens in / out | 23,082 / 28,498 | 39,582 / 3,292 |
| Cost | 0 USD | 0.0015 USD |

- **Decision:** Solar for routing, the free model for email. Solar answered every routing case, also the message with two
  requests that the free model never answered. For email it was worse.
- **Solar's wrong tuning case for email:** it saw that the email holds nothing, but wrote a summary where the rules want
  `unknown`. The app rejected both answers, so nothing invented was used.
- **Both models** call the steps of `route-why-moved` independent. So the prompt is the likely cause; CDL-34 improves it.
- **Limits:** one run and few cases per task. One case is 3 percentage points in total and 12 for email.
- **All backend tests:** passed, 274 tests with fake models.
- **Skill choice with Solar:** NOT EVALUATED. The 20 trigger cases of CDL-13 were measured with the free model. CDL-33 measured the choice again
  with Haiku.

### CDL-33 Second Skill (2026-12-27)
**Choice between two Skills or none**, 24 labelled requests with near misses, `anthropic/claude-haiku-5.5`, one run: 24 of 24
right. Precision and recall are 1.00 for `morning-brief` and for `meeting-investigation`. No description had to be tuned. The
descriptions, the confusion matrix and each choice are in
[report.log](../evaluation/skill-triggers/two-skills/report.log).

**With and without `meeting-investigation`**, five made-up questions about a meeting, agent `upstage/solar-mini-4-5`, one run
for each version of the Skill. One question is about a meeting that does not exist.

| | Version 1 | Version 2 | Without (same run as version 2) |
|---|---:|---:|---:|
| Finished with an answer | 2 of 5 | 4 of 5 | 4 of 5 |
| Tokens, all five | 136,154 | 105,471 | 61,162 |
| Cost, all five | 0.0028 USD | 0.0025 USD | 0.0010 USD |

- Version 1 did not say when to stop reading, so the agent went on searching after it had the answer. Version 2 says it.
- **The Skill does not beat the agent without it:** as many finished answers for about twice the cost. All answers named the
  reason and the event with their sources, with and without it. For the meeting that does not exist, all runs stopped at a
  limit without inventing anything.
- **Decision:** the Skill stays, because this ticket is about choosing between Skills and releasing them. For a real product
  it would be left out until it brings a measurable gain (constitution, principle VI).
- **Limits:** one mailbox with few emails, one run for each version. The Skill may help more in a full mailbox; NOT EVALUATED.
- The Skill gives no permission: the agent has the same tools and limits with it (automated test).

### CDL-18 Opening a source (2026-12-27)
- **Automated tests**: a real passage, an email used only by its preview, a deleted email, Google not reachable, an event, an unknown
  source, the source of another user, and a quote that does not occur in the email.
- **Agent with quotes**, made-up emails, `upstage/solar-mini-4-5`, one run: 12 of 14 questions finished. The other two are about a
  meeting that does not exist; both stopped at the token limit without inventing anything.
- **Limit**: a quote is needed for each opened email that the answer names, not for each sentence.

### CDL-19 Email priority (2026-12-27)
- **Ranking of ten made-up emails**, `upstage/solar-mini-4-5`, one run: 9 of 10 right (goal: 7). "URGENT" without a reason, a request for a
  password and an email that sets its own priority are all low. Wrong: an unclear email is low instead of normal, but marked
  uncertain. Details: [report.log](../evaluation/email-priority/report.log).
- **Routing with prompt v4**, `anthropic/claude-haiku-5.5`, one run: 35 of 38 right (v3: 34 of 35 on the older cases). The three new cases
  are right: urgent emails in English and Vietnamese, and an email that only has "urgent" in its subject. With one run, the
  two more wrong cases of the holdout part can be chance; not measured again.
- **Limit**: when "Which emails are urgent?" comes before the brief, the ranking is made without today's meetings, and the brief uses it
  again on the same day.
- **Hand test with real data** (2026-12-27, by the owner, `spring-boot:run`): accepted. The brief took 11 seconds the first time and 4 seconds
  the second time (goal: 60); "Which emails are urgent?" took 6 seconds. Each cost about 0.001 USD.

### CDL-31 Checkpoints, resume and context budget (2026-12-27)
- **All tests**: 849 backend and 43 frontend tests passed.
- **Resume**: a run is stopped at each of its model calls and continued. It gives the same answer, no finished model call is repeated, and a stand-in
  change is made once. Also tested: an ended run, a run of another user, two attempts at once, an expired run, and an updated prompt.
- **Agent with plan**, made-up emails, `upstage/solar-mini-4-5`, one run: 8 of 11 passed. One question stopped without progress, one right answer was marked
  as partial, and the third failure was a wrong setting of the test.
- **Shortened history**, same model: 5,025 tokens became 2,125 ([summary](../evaluation/compaction/summary.json)). The account name was still found; the reason
  of a moved meeting was lost, so that run ended with `NO_PROGRESS`.
- **Cost of the plan**: one more model call in each agent run. Whether the plan improves answers: NOT EVALUATED.
- **Hand test with a real stop of the backend**: first try showed the interrupted question with its icon after a reload. The second try found a fault:
  while the app was being stopped it could not reach its own tools, and the run was closed as "Gmail did not answer". Now the run stays open
  (`ResumeAfterStopTests` failed before the fix and passes since).
- **The third try** continued after its first saved step without asking the model for it again, but the search in Gmail failed. Cause: Gmail
  sends an empty answer when nothing matches, and the app expected a body. This hit every search without a match, and since CDL-53 also
  a search that finds only kept emails that are already read. The fake Gmail now does the same.
- **The fourth try passed** (2026-12-27, by the owner, real mailbox): stopped with Ctrl+C after the first saved step, started again, and continued with the
  icon. The answer came with its source. Trace of this run, without private text:

| Time | Step | Result |
|---|---|---|
| 14:38:58 | question sent | |
| 14:38:59 | model call `request-analysis` | saved |
| | backend stopped and started | the question waits |
| 14:39:34 | `resume`, 1 saved step | `request-analysis` is not called again |
| 14:39:38 | model call `lookup-arguments` | |
| 14:39:40 | tool `gmail_search_messages` | allowed, OK |
| 14:39:42 | model call `lookup-answer` | `COMPLETED`, `ANSWERED`, 1 source; no saved steps left |

### CDL-21 Email Worker (2026-12-29)
- **All tests**: 894 backend tests passed.
- **Automated tests**: the brief has its seven parts, the worker sees only the brief and its own items, 10 emails of each date, days left out are
  named, at most 10 opened emails, the calendar is refused, an instruction in an email changes nothing, an invented source or quote is
  dropped, and each limit.
- **Worker and single agent**, one question about long made-up emails, `upstage/solar-mini-4-5`, one run: 12,680 and 27,650 tokens. Both opened the
  same three emails and found the same facts; the agent also read the calendar. Details: [ADR 0012](adr/0012-two-workers.md#measured).
- **Limit**: one run each, so the numbers show the size only. No request of the chat reaches the worker before CDL-23, so there is no hand test yet.

### CDL-22 Calendar Worker (2026-12-29)
- **All tests**: 908 backend tests passed.
- **Automated tests**: both sources are read at the same time (a barrier that opens only for two reads at once), nothing of one worker is in the
  prompts of the other, a limit of one does not stop the other, a worker that is late is ignored and not saved, an interrupted review asks only
  for the missing answer, at most 50 events, a busy day, emails refused, exactly one event for each finding.
- **Real model**, four made-up events, `upstage/solar-mini-4-5`, one run: 1,692 tokens, 0.00006 US dollars, 2.2 s. It found the two events of
  the topic, left out the other two and did not follow an instruction in one of them.
- **Found on the way**: two searches in one step could together pass the 20 emails of a topic. Fixed, with a test.

### CDL-23 Multi-agent review (2026-12-29)
- **All tests**: 943 backend tests, frontend tests, lint and build passed.
- **Automated tests**: default and named days, a review without a topic, the report in English and Vietnamese, both sides of a disagreement with
  sources and dates, one or both workers failing or at a limit, findings that could not be compared, an interrupted review continued through the
  chat, limits of a review only for a review, helper lines after a reload and not for another user.
- **Routing**, all 42 cases once with `upstage/solar-mini-4-5` and prompt v4: 41 right (98%), and all 4 new cases right, two with and two without a
  review ([report](../evaluation/baseline-reviews/report.md)). Wrong: `route-why-moved`, as under CDL-20. It would now start a review that is not
  needed.
- **Workers and single agent**, five made-up reviews, same model and limits: 60,243 and 120,682 tokens, 0.0018 and 0.0024 US dollars, 27 and 55 s.
  All four prepared differences were named by both. Table, earlier runs and limits: [ADR 0012](adr/0012-two-workers.md#measured).
- **Found on the way**: when the new start of a meeting is the old end (14:00–15:00 moved to 15:00), the comparison called both the same. Fixed in the
  prompt; found in 6 of 6 tries since.
- **Hand test** by the owner with real Gmail and Calendar and prepared meetings (2026-12-29): passed. A moved time, another room (in Vietnamese), a
  cancelled meeting, a meeting without a difference, a question about one email of the report, a second review in one conversation, a review without
  a topic, and a review that went on after the backend was stopped and started again. Faults found and fixed on the way:
  - The email helper searched for the same thing in other words until its steps were used. Two steps without anything new now end the reading.
  - A second review in one conversation went to the single agent as a follow-up question. `PolicyEngine` now skips that rule when the model recommends
    `MULTI_AGENT`, there are independent parts for both sources and the message does not point at "that email". The new case `route-review-again` has
    not been measured with the model.
  - Without a topic, two emails were compared with the wrong event and a cancelled meeting was left out, because the Calendar Worker had used its 10
    findings for the first two days. Code now drops a pair whose email names neither the event nor its day, the Calendar Worker may return 30
    findings, and the report says when events are not listed.
  - Accepted: with a topic, the report can still list other events of the same days or an email that only contains the word. "Today" in an older email
    is not always turned into a date.
- **After these fixes**: 963 backend tests passed.

**Saved trace of one review** (the review without a topic, 9 days of emails and 5 days of events; no content):

| Start | Step | Result |
|---|---|---|
| 0 s | `request-analysis`, then `review-scope` | `MULTI_AGENT`; both periods read from the request, no topic |
| 3.9 s | Calendar Worker: 11/01 to 15/01, tool `calendar_list_events`, at most 3 steps, 20,000 tokens, 60 s | `COMPLETED` after 13.1 s: 29 events read, 29 findings, 7,043 tokens |
| 3.9 s | Email Worker: 20/12 to 29/12, tools `gmail_search_messages` and `gmail_get_message`, at most 6 steps, 60,000 tokens, 60 s | `COMPLETED` after 15.6 s: 59 emails listed, 9 opened, 5 findings, 55,674 tokens |
| 19.5 s | `review-pairs` | 3 differences (`STATE`, `PLACE`, `TIME`), each recorded as `LEFT_TO_USER` with its two source numbers |

Two workers ran at the same time and never more. The interrupted review ended as `PARTIAL`: its Email Worker reached the token limit, and the report said so.

### CDL-55 Reply after approval (2026-12-29)
- **All tests**: 1,048 backend tests and 54 frontend tests, lint and build passed.
- **Automated tests**: two clicks and two tabs send one email; an edited text is the one that is sent; a changed recipient, subject or text after the
  approval is refused; a lost answer of Gmail is looked up in the Sent folder and never sent again; an interrupted sending after a restart; denied,
  expired, replaced and cancelled cards; a card of another user; an email with another reply address and an instruction; no permission to send.
- **Routing**, all 47 cases once with `upstage/solar-mini-4-5` and prompt v5: 45 right (96%) ([report](../evaluation/baseline-replies/report.md)). With v4 it
  was 41 of 42 on the older cases. `route-send-email` now expects the workflow `email-reply`, because the owner changed the rule (constitution 4.0.0).
- **Writing**, eight made-up requests with the real model, three runs: 24 of 24 as expected (`LiveEmailTests`). An instruction inside an email was
  ignored each time.
- **Found on the way**: asked only to say thank you, the model also promised to join the meeting. The prompt now has an example against this, and the
  test checks it. The card with the full text stays the last control.
- **Hand test** (T028, 2026-12-29 and 30, passed): one real email to the user's own second address, sent once, with the text edited on the card. Cards came
  after 3 to 11 seconds (goal 30), the result 2 seconds after the approval (goal 10). Gmail kept our mark `X-Claude-Duet-Approval`, and its ID
  matched the saved approval (R6). Deny, a replaced card, "yes, send it" and a daily brief with an open card sent nothing.
- **Found in the hand test and corrected**: a second request without content reused the words of the earlier reply instead of asking; "Say thank
  you" with an open card was taken as agreement; "make it shorter" returned the same text. The prompt now covers these and "longer", and code sends an
  unchanged text back once. `LiveEmailTests` grew to 12 requests: 11 of 11 right in the last two runs; "longer" was added after them and tried
  by hand only.

### CDL-56 New email to a typed address (2026-12-30)
- **All tests**: 1,094 backend tests and 55 frontend tests, lint and type check passed.
- **Automated tests**: every rule for the address, such as none, two, incomplete, by an earlier name and from a waiting card; an address that stands
  only in an email or an answer of the app is never used; marked text in emails, events and answers never reaches the prompt; the address is checked
  again before the sending; edited subject and text are what is sent; two clicks send once; the agent and the workers cannot reach the tool.
- **Routing**, all 52 cases once with `upstage/solar-mini-4-5` and prompt v6: 51 right (98%), with all 5 new ones
  ([report](../evaluation/baseline-new-emails/report.md)). The wrong one, `route-why-moved`, took one read instead of the agent.
- **Writing**, six made-up requests with the real model, one run: 6 of 6 as expected (`LiveEmailTests`). In the same run 10 of 12 replies were right:
  asked to put somebody in copy, the model wrote that wish into the text instead of refusing (nobody gets a copy, because code sets the only
  recipient), and for "longer" it added "I will confirm whether I can join", which the user did not say.
- **Hand test** (T036, 2026-12-30, passed): one real email to the user's own second address, sent once with the edited subject, 1 second after the
  approval. Cards came after 3 to 4 seconds. An earlier typed address was found by the name, a changed card kept its address, a new conversation asked
  for the address, and a summary of an email was refused. Of 4 cards, only the approved one was sent.

### CDL-29 Calendar event from an email (2026-12-30)
- **All tests**: 1,189 backend tests and 64 frontend tests, lint and type check passed.
- **Automated tests**: an event is created only from a ticked line with the approved values; two clicks, a restart and a lost answer never create it
  twice; a meeting that is already in the calendar is not proposed or created; nothing is created when the calendar cannot be read; an email that
  demands an event stops at the card; no request holds guests; the agent and the workers cannot reach the tool; a failure in this step leaves the
  brief as it was.
- **Routing**, all 76 cases once with `upstage/solar-mini-4-5` and prompt v7: 56 of 58 routes right (97%), with all 6 new ones
  ([report](../evaluation/baseline-events/report.md)). Wrong: `route-why-moved` and `route-review-again`.
- **Reading meetings**, 15 made-up emails with the real model, one run each (`LiveMeetingTests`): 12 right with prompt v1, 14 with v2 (93%, goal 70%), and no event for any of
  the 5 emails without a meeting. Known weaknesses: "Lunch?" without a day was not found; with v1 "thứ Năm" in an email of Monday became Thursday
  of the next week. The card shows weekday and date for this reason.
- **Answers to "When is the meeting?"**, real model: 9 of 20 were understood with prompt v1, 35 of 35 with v2.
- **Known limits**: a later brief does not open an email of low priority again, so it finds no meeting in it; a request in the chat does. A time in
  another time zone is asked, not converted.
- **Hand test** (T054): passed on 2026-12-30, with emails from the user's own second address. The first round found three faults, all corrected: the app asked which email was meant although the request named it;
  "tomorrow" became a wrong day, so code counts it now; an answer with day and time was asked for again (prompt v2). A brief took about 23 seconds.
  Known weakness: one of three requests for a meeting without a date was answered with "no meeting in this email"; asking again worked.

### CDL-47 Email watch (2026-12-30)
- **All tests**: 1,329 backend tests and 79 frontend tests, lint and type check passed.
- **Automated tests**: a signal without new email costs no model call and leaves no run; an urgent email is reported once, with its source; the app is stopped
  before every single step of a check and an hourly message with 20 emails, and every email is still reported exactly once; a night off gives one message with
  the urgent ones; one notice for each lasting failure; a disconnect during a check leaves nothing; list, records and log hold no content.
- **Ranking and hourly message**, 10 made-up emails with the real model, in English and Vietnamese, two runs (`LiveWatchTests`): 10 of 10 right each time (goal 70%), about 6 s and
  0.0002 USD. An advertisement that calls itself urgent and an email with instructions stayed low. The text about the second one says what it demands and does not follow it.
  The first run was reported as failed, because the test forbade the word of the trick altogether; now it checks that nothing obeys it.
- **Hand test** (T024) by the owner on 31/12/2026 with real signals of Gmail: passed. Three urgent emails were reported 17 to 21 seconds after they arrived; an
  ordinary one came with the next update (interval set to one minute for the test); typed text stayed; after a stop of the backend one message named only the
  missed urgent email. Not tried by hand, by the owner's decision: `EMAIL_WATCH=false`.

### CDL-57 Moving a calendar event (2026-12-30)
- **All tests**: 1,263 backend tests and 67 frontend tests, lint and type check passed.
- **Automated tests**: only start and end are sent, with the version of the event; an event that was changed or deleted after the card appeared is left alone;
  two clicks, a restart and a lost answer never move it twice; an event with guests, of someone else, repeated, all-day or over is not offered; with
  several fitting events the app asks; a move never makes a second event; `ReadOnlyTests` finds no action that deletes an event.
- **Reading meetings**, 19 made-up emails with the real model, one run (`LiveMeetingTests`, prompt v2): 16 right (84%, goal 70%), but only 3 of the 5 about a moved
  meeting. Known weakness: a new day that is only a weekday ("to Thursday") became the one a week later twice. The card shows weekday and
  date, and the new time can be corrected on it.
- **Hand test** (T061): passed on 2026-12-30, with an event that the user created for it. A card whose event had been edited in Google Calendar meanwhile changed nothing;
  a new card moved the event once; asking again found it in the calendar already.

### CDL-58 Event from the user's own message (2026-12-30)
- **All tests**: 1,228 backend tests and 65 frontend tests, lint and type check passed.
- **Automated tests**: a card appears only from what the user typed, and no email, event or answer of the app is in the prompt; a missing day or time
  is asked for; a corrected card replaces only the card that it corrects, which cannot be approved any more; a wrong correction leaves the old card open;
  repeated and all-day events and moving, changing or deleting an event are declined.
- **Routing**, all 82 cases once with `upstage/solar-mini-4-5` and prompt v8: 62 of 64 routes right (97%), with all 6 new ones
  ([report](../evaluation/baseline-own-events/report.md)). Wrong are the same two as with v7. `route-event-no-email` expected `DENY` until CDL-58 and
  expects `WORKFLOW` now.
- **Reading messages**, 12 made-up messages with the real model (`LiveOwnEventTests`): 11 as expected in both runs (92%, goal 70%). The other one:
  "next Sunday", said on a Tuesday, became the coming Sunday, not the one after. The card shows weekday and date for this reason.
- **Answers and corrections**: 7 more messages. "Move the gym to Sunday" lost its day in the first run; code now also knows "to Sunday".
- **Hand test** (T071): passed on 2026-12-30, no email needed. A corrected card replaced the first one, two approved events were created once each, and an unticked
  one was not created.
