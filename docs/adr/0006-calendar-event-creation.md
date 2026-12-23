# 0006. Calendar event creation with approval

Status: Accepted (2026-12-23)

## Context
The [brief](../project-brief.md) denies calendar writes in the MVP. The project owner wants the assistant to be able to create events.

## Decision
Add one write tool, `calendar_create_event`, in CDL-29. It is `ASK`: the user approves the exact event first, through the same approval step as Gmail drafts. It writes to the primary calendar only and accepts no attendees, because inviting people sends them messages. Changing and deleting events stays unavailable.

## Consequences
- Differs from the brief's permission matrix; this record is the reason. Constitution amended to 2.0.0.
- Needs the wider `calendar.events` scope, requested only from CDL-29, so the user consents again then.
- That scope also permits changes and deletion, so our code must prevent them and a test must prove it.
- Adds about 2 h beyond the 40 h timebox. It is P2 and the first ticket to drop.
