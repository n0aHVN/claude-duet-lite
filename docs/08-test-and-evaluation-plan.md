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
| Retrieval | Recall@k; groundedness of answers | CDL-30 |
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

### CDL-10 Calendar read connector (2026-12-24, not finished)
| Check | Result |
|---|---|
| All backend tests | Passed, 409 tests |
| Whole-day, recurring, cancelled and other time zone events, missing fields, more than 20 attendees, empty range, limits, unfinished pages, missing Calendar permission while Gmail works | Passed, automated with a fake Calendar |
| No event content or token in logs and messages | Passed, automated |
| One live read of a connected calendar | NOT RUN: the owner starts it, see the [quickstart](../specs/001-connectors-mcp/quickstart.md) |

### CDL-9 Gmail read connector (2026-12-24, not finished)
| Check | Result |
|---|---|
| All backend tests | Passed, 388 tests |
| Search, open, limits, empty result, missing fields, Spam and Trash, retries, time limit, disconnect during a read | Passed, automated with a fake Gmail |
| No email content, search text or token in logs and messages | Passed, automated |
| One live read of a connected mailbox | NOT RUN: the owner starts it, see the [quickstart](../specs/001-connectors-mcp/quickstart.md) |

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
- **Skill choice with Solar:** NOT EVALUATED. The 20 trigger cases of CDL-13 were measured with the free model.
