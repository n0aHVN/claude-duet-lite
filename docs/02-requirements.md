# Requirements

Status: Draft. Acceptance criteria are on the linked tickets in the [backlog](backlog.md).

## User stories
| ID | As a user, I want… | Ticket |
|---|---|---|
| US-01 | a consolidated daily brief of emails and meetings | CDL-16 |
| US-02 | actionable messages highlighted with a reason | CDL-19 |
| US-03 | accurate upcoming meetings from Calendar | CDL-10 |
| US-04 | a prepared reply that I control, never auto-sent | CDL-24 |
| US-05 | to inspect tools, evidence and stop reason | CDL-26 |
| US-06 | each request routed to a suitable pattern | CDL-14 |
| US-07 | email and calendar analyzed independently, then reconciled | CDL-23 |
| US-08 | a meeting announced in an email prepared as a calendar event, created once I approve its exact details | CDL-29 |
| US-09 | answers about my project documents with their sources | CDL-30 |
| US-10 | the app to remember which senders matter to me | CDL-37 |
| US-11 | to upload a document and ask about it | CDL-39 |

## Functional requirements
| ID | Requirement | Tickets |
|---|---|---|
| FR-01 | Authenticate with Google and store tokens securely | CDL-8 |
| FR-02 | Read bounded sets of Gmail messages and Calendar events | CDL-9, CDL-10 |
| FR-03 | Expose external access only through registered MCP tools | CDL-11 |
| FR-04 | Select the execution mode by backend policy | CDL-12, CDL-14 |
| FR-05 | Run the registered Daily Brief workflow | CDL-13, CDL-16 |
| FR-06 | Run a bounded single-agent investigation | CDL-15 |
| FR-07 | Run two isolated workers under an orchestrator | CDL-21–23 |
| FR-08 | Attach and validate evidence for factual claims | CDL-18 |
| FR-09 | Require approval before creating a draft | CDL-24 |
| FR-10 | Record a trace for every run | CDL-16, CDL-26 |
| FR-11 | Trigger the brief on a local schedule | CDL-27 |
| FR-12 | Prepare a calendar event from a meeting email and require approval before creating it; never change, delete or invite | CDL-29 |
| FR-13 | Search project documents and cite the chunks used | CDL-30 |
| FR-14 | Continue a stopped run without repeating finished steps or side effects | CDL-31 |
| FR-15 | Score a brief and revise it at most once, returning the better version | CDL-32 |
| FR-16 | Keep per-user memory of important senders that the user can view, edit and delete | CDL-37 |
| FR-17 | Stop all model calls with one setting and return to an earlier prompt version | CDL-35 |
| FR-18 | Upload, list and delete `.md` and `.txt` documents | CDL-39 |

## Non-functional requirements
| ID | Area | Requirement |
|---|---|---|
| NFR-01 | Bounds | ≤20 model turns, worker depth 1, fan-out 2, stop after 3 identical calls without progress |
| NFR-02 | Reliability | Transient retries ≤3, idempotent read retries ≤2, correction ≤1, no auth, draft or event-creation retries |
| NFR-03 | Security | Least privilege; secrets never in prompts or traces |
| NFR-04 | Accuracy | 100% of tool calls schema-checked; ≥90% schema-valid model output on the evaluation set |
| NFR-05 | Cost and latency | Configurable per-run and per-day caps; report cost per run and per day, average and P95 latency |
| NFR-06 | Observability | All non-production runs traced, sanitized before storage |
| NFR-07 | Consistency | Each evaluation case runs at least 3 times; pass@k and pass^k reported |
| NFR-08 | Context | Compact at a configurable 70–80% of the context budget |
