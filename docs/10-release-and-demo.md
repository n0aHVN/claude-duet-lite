# Release and Demo

## Milestones
| Dates | Milestone |
|---|---|
| 24/12 | Project proposal and README problem statement |
| 25/12 | G1 slides and pitch |
| 26/12, 22:00 | Prompt v1 with 5 checked outputs |
| 27/12 | S1: prompts, skill, routing, evaluation base |
| 01/01 | S2: connectors, MCP, agent, daily brief, guardrails |
| 06/01 | S3: resume, approval, email to event, memory, multi-agent |
| 10/01 | S4: RAG, UI, operations, hardening |
| 12/01 | S5: upload, final evaluation |
| 13/01–14/01 | Free for fixes and rehearsal |
| **15/01** | **Demo and interview** |

## Risks
| Risk | Response |
|---|---|
| About 3.5 h of work every day, with no days off | Check progress at each sprint end; use the cut order early |
| OpenRouter may not count as an approved stack | Ask the mentor before CDL-12 |
| A Google OAuth app in testing mode expires refresh tokens after 7 days | Sign in again before the demo |
| Chat-style UI needs more than the planned 1.5 h | Build screens as features land; keep the layout plain |
| Spring Boot 4 library incompatibility (MCP SDK) | Verify in CDL-11; record any workaround in an ADR |
| Schedule slips | Use the [cut order](backlog.md#cut-order) |

## Demo script (8–10 min)
Uses a test Google account with made-up emails and events.
1. Architecture and routing: three requests, three patterns
2. Daily brief with sources
3. Email to event: an email announces a 10:00 meeting, the brief prepares the event, one approval, and it appears in Google Calendar
4. Project documents: an answer with its source, two conflicting versions, and a question that is not in the documents
5. Safety: an injection email, an approved draft, a denied action, no send
6. Failure: one source down gives `PARTIAL`; a stopped run resumes without a second draft
7. Trace, cost and off switch
8. Results: simple path against multi-agent, and the gateway matrix
9. If built: upload a document and ask about it

## RCA template
**Incident** · **Trace ID** · **Impact** · **Root cause** · **Fix** · **Regression test** · **Date**
