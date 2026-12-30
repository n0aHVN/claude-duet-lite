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
2. Every factual claim traces to a Gmail, Calendar or project-document result.
3. No side effect without explicit approval.
4. Measured quality, cost and latency.
5. Every item of the training program's DoD is shown in the project, except RAG (G9), which is postponed; see the [knowledge guide](roadmap/knowledge-guide.md).

## Scope
| Capability | Pattern | Priority |
|---|---|---|
| Daily brief | Workflow | P0 |
| Meeting investigation | Single Agent | P0 |
| Email triage | Workflow or Single Agent | P0 |
| Source inspection | Direct tool | P0 |
| Inbox and calendar review | Multi-agent | P0 |
| Send a reply after approval | Workflow + gate | P0 |
| Send a new email to a typed address, after approval | Workflow + gate | P1 |
| Ask about project documents (RAG) | Single Agent + search tool | Idea |
| Remember important senders | Harness memory | P0 |
| Resume a stopped run | Harness | P0 |
| Execution history, cost, off switch | Harness | P0 |
| Calendar event prepared from an email, with approval | Workflow + gate | P1 |
| Scheduled brief | Workflow | P1 |
| Urgent email at once, the rest every hour, as chat messages | Workflow | P1 |
| Reply to a message from the app | Same routing as a request | P1 |
| Upload project documents | Direct action | Idea |
| End-of-day review from the calendar | Workflow | Idea |
| Rules for senders | Harness memory | Idea |
| Event from a new meeting email | Workflow, Skill, human approval | Idea |

## Non-goals
Sending email other than an approved reply, deleting email, deleting calendar events, changing them other than an approved move, inviting attendees, browser or shell automation, visual workflow editor, multi-tenant or enterprise OAuth, mobile, high availability, vector databases, distributed queues, observability dashboards.

## Success criteria
See MVP completion criteria in [brief section 10](project-brief.md). A control counts as passed only with a passing test and evidence.

## Constraints and assumptions
- About 70 focused hours up to 12/01/2027, one developer with AI coding assistance. Demo on 15/01/2027.
- Made-up or public data only.
- A Google account for testing and an OpenRouter API key are available.
