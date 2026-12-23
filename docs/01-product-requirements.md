# Product Requirements

Status: Draft · Source: [project brief](project-brief.md)

## Problem
Planning a day means checking Gmail and Calendar by hand, and assistants that summarize them can invent facts or act without consent.

## Users
| User | Need |
|---|---|
| Primary: one person with a Google account | A trustworthy daily view and help with follow-ups |
| Reviewer: senior engineer, tech lead, architect | Evidence that the engineering controls work |

## Goals
1. Show Workflow, Single Agent and Multi-agent + Orchestrator under one Harness.
2. Every factual claim traces to a Gmail or Calendar result.
3. No side effect without explicit approval.
4. Measured quality, cost and latency.

## Scope
| Capability | Pattern | Priority |
|---|---|---|
| Daily brief | Workflow | P0 |
| Meeting investigation | Single Agent | P0 |
| Email triage | Workflow or Single Agent | P0 |
| Source inspection | Direct tool | P0 |
| Inbox and calendar review | Multi-agent | P1 |
| Draft reply with approval | Single Agent + gate | P1 |
| Create calendar event with approval | Single Agent + gate | P2 |
| Scheduled brief | Workflow | P1 |
| Execution history | Harness | P1 |

## Non-goals
Sending or deleting email, changing or deleting calendar events, inviting attendees, browser or shell automation, visual workflow editor, multi-tenant or enterprise OAuth, mobile, high availability, RAG, distributed queues, observability dashboards.

## Success criteria
See MVP completion criteria in [brief section 10](project-brief.md). A control counts as passed only with a passing test and evidence.

## Constraints and assumptions
- 40 focused hours, one developer with AI coding assistance.
- A Google account for testing and an OpenRouter API key are available.
