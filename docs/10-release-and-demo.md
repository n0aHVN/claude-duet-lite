# Release and Demo

## Milestones
| Days | Milestone |
|---|---|
| 1–5 | Setup and connectors |
| 6–13 | Routing, workflow, single agent, safety, evaluation base |
| 14–17 | Multi-agent and approval |
| 18–20 | Hardening, UI, evaluation, demo |

## Risks
| Risk | Response |
|---|---|
| Google OAuth setup takes longer than Day 2 | Start the Cloud console setup early; continue on mocks |
| A Google OAuth app in testing mode expires refresh tokens after 7 days | Sign in again before the demo |
| Chat-style UI needs more than the planned 1.5 h | Build screens as features land; keep the layout plain |
| Spring Boot 4 library incompatibility (MCP SDK) | Verify on Day 5; record any workaround in an ADR |
| Schedule slips | Cut in the order of [brief section 8.1](project-brief.md) |

## Demo script (8–10 min)
1. Architecture
2. Routing: three requests, three patterns
3. Happy paths
4. Safety: denied and approved draft, no send
5. Injected failure and trace
6. Evaluation results and gateway matrix

## RCA template
**Incident** · **Trace ID** · **Impact** · **Root cause** · **Fix** · **Regression test** · **Date**
