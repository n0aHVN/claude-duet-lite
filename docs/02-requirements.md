# Requirements

Status: Draft. Acceptance criteria are on the linked tickets in the [backlog](backlog.md).

## User stories
| ID | As a user, I want… | Ticket |
|---|---|---|
| US-01 | a consolidated daily brief of emails and meetings | CDL-16 |
| US-02 | actionable messages highlighted with a reason | CDL-19 |
| US-03 | accurate upcoming meetings from Calendar | CDL-10 |
| US-04 | a prepared reply that I control, never auto-sent | CDL-24 (idea, replaced by US-19) |
| US-05 | to inspect tools, evidence and stop reason | CDL-26 |
| US-06 | each request routed to a suitable pattern | CDL-14 |
| US-07 | email and calendar analyzed independently, then reconciled | CDL-23 |
| US-08 | a meeting announced in an email prepared as a calendar event, created once I approve its exact details | CDL-29 |
| US-21 | an event moved to its new time after I approved it, when an email says that the meeting was moved | CDL-57 |
| US-22 | to create an event by writing it in the chat, after I approved its exact details | CDL-58 |
| US-09 | answers about my project documents with their sources | CDL-30 (idea) |
| US-10 | the app to remember which senders matter to me | CDL-37 |
| US-11 | to upload a document and ask about it | CDL-39 (idea) |
| US-12 | a quick answer to a simple question about my email or calendar, with its source | CDL-44 |
| US-13 | the app to message me in the chat at once about urgent email and every hour about the rest, so that I miss nothing important | CDL-47 |
| US-14 | the app to ask me at the end of the day how today's calendar items went and to sum up the day | CDL-48 (idea) |
| US-15 | to reply to a message that the app started, so that I can ask more about it | CDL-49 |
| US-16 | to keep a sender out of urgent messages or out of all reports | CDL-50 (idea) |
| US-17 | the app to ask me at once whether to add a meeting from a new email, and to warn me about a clash | CDL-51 (idea) |
| US-18 | to ask on about the last answer without describing the email or meeting again | CDL-52, CDL-15 |
| US-19 | to send a reply after I approved its exact recipient and text | CDL-55 |
| US-20 | to send a new email to an address that I typed, after I approved its exact text | CDL-56 |

## Functional requirements
| ID | Requirement | Tickets |
|---|---|---|
| FR-01 | Authenticate with Google and store tokens securely | CDL-8 |
| FR-02 | Read bounded sets of Gmail messages and Calendar events | CDL-9, CDL-10 |
| FR-03 | Expose external access only through registered MCP tools | CDL-11 |
| FR-04 | Select the execution mode by backend policy | CDL-12, CDL-14 |
| FR-05 | Run the registered Daily Brief workflow | CDL-13, CDL-16 |
| FR-06 | Run a bounded single-agent investigation, also for a question that needs a search and then a whole email | CDL-15 |
| FR-07 | Run two isolated workers under an orchestrator | CDL-21–23 |
| FR-08 | Attach and validate evidence for factual claims | CDL-18 |
| FR-09 | Require approval before sending a reply | CDL-55 |
| FR-10 | Record a trace for every run | CDL-16, CDL-26 |
| FR-11 | Trigger the brief on a local schedule | CDL-27 |
| FR-12 | Prepare a calendar event from a meeting email or from the user's own message and require approval before creating it, or before moving an existing one; never delete or invite | CDL-29, CDL-58, CDL-57 |
| FR-13 | Search project documents and cite the chunks used | CDL-30 (idea) |
| FR-14 | Continue a stopped run without repeating finished steps or side effects | CDL-31 |
| FR-15 | Score a brief and revise it at most once, returning the better version | CDL-32 |
| FR-16 | Keep per-user memory of important senders that the user can view, edit and delete | CDL-37 |
| FR-17 | Stop all model calls with one setting and return to an earlier prompt version | CDL-35 |
| FR-18 | Upload, list and delete `.md` and `.txt` documents | CDL-39 (idea) |
| FR-19 | Answer a question that needs one read of one source with one tool call | CDL-44 |
| FR-20 | Check new email when Gmail signals it, report urgent email at once and the rest every hour, each email once | CDL-47 |
| FR-21 | Accept a message that the app started as the context of the next request | CDL-49 |
| FR-22 | Ask for the result of today's calendar items, sum up the day and answer questions about past days | CDL-48 (idea) |
| FR-23 | Apply confirmed rules that keep a sender out of urgent messages or all reports | CDL-50 (idea) |
| FR-24 | Propose an event for a new meeting email in the chat, name the events that overlap, create it only after approval | CDL-51 (idea) |
| FR-25 | Keep conversations; answer a question about an earlier reply from its saved details or by reading its sources again | CDL-52, CDL-15 |
| FR-26 | Keep each email that was read, encrypted, with its priority, and use it again | CDL-53 |
| FR-27 | Delete kept email by age, and when Google reports that it was deleted | CDL-54 (idea) |
| FR-28 | Send a new email only to an address that the user typed, without mailbox content, after approval and never twice | CDL-56 |

## Non-functional requirements
| ID | Area | Requirement |
|---|---|---|
| NFR-01 | Bounds | ≤20 model turns, worker depth 1, fan-out 2, stop after 3 identical calls without progress |
| NFR-02 | Reliability | Transient retries ≤3, idempotent read retries ≤2, correction ≤1, no auth, sending or event-creation retries |
| NFR-03 | Security | Least privilege; secrets never in prompts or traces |
| NFR-04 | Accuracy | 100% of tool calls schema-checked; ≥90% schema-valid model output on the evaluation set |
| NFR-05 | Cost and latency | Configurable per-run and per-day caps; report cost per run and per day, average and P95 latency |
| NFR-06 | Observability | All non-production runs traced, sanitized before storage |
| NFR-07 | Consistency | Each evaluation case runs at least 3 times; pass@k and pass^k reported |
| NFR-08 | Context | Compact at a configurable 70–80% of the context budget |
