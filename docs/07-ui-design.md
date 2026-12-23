# UI Design

Status: Planned (CDL-26). Today only a health-status home page exists.
A calm three-column chat layout in the style of Claude Duet, with this project's own name and icon (no Anthropic logo).

## Main screen
```text
┌──────────────┬────────────────────────────────────┬──────────────────────┐
│ + New task   │          ┌───────────────────────┐ │ Progress             │
│              │          │ Prepare my daily brief│ │  ✔ Choose pattern    │
│ Recent       │          └───────────────────────┘ │  ✔ Read Gmail        │
│ • Daily brief│ ▸ Workflow · 3 tool calls          │  ✔ Read Calendar     │
│ • Alpha mtg  │ Here is your brief.                │  ● Write summary     │
│ • Review     │ Priorities                         │ Sources              │
│              │  • Reply about the budget    [E1]  │  E1 Budget question  │
│              │ Meetings                           │  C1 Project Alpha    │
│              │  • 10:00 Alpha sync          [C1]  │ Run details          │
│              │ ┌────────────────────────────────┐ │  Route and reason    │
│              │ │ Ask anything…              [↑] │ │  Status · cost · time│
│              │ └────────────────────────────────┘ │                      │
└──────────────┴────────────────────────────────────┴──────────────────────┘
```

## Components
| Component | Behaviour |
|---|---|
| Task list | Past runs; this is the run history |
| Conversation | One request, one result; no follow-up memory |
| Progress | Polls the run about once a second; streaming only if time allows |
| Source tags | Open the excerpt |
| Approval card | Inline: draft or event preview, expiry, **Approve** / **Deny** |
| Run details | Recommended and selected pattern, reason, tool calls, stop reason |

## States
Empty, running, `COMPLETED`, `PARTIAL` (names the missing source), `WAITING_APPROVAL`, `FAILED`, `LIMIT_REACHED`.

## Out of scope
File uploads, model picker, settings page, charts.
