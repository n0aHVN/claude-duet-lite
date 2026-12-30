# 0006. Calendar event creation with approval

Status: Accepted (2026-12-23)

## Context
The original project brief denied calendar writes in the MVP. The project owner wants the assistant to be able to create events.

## Decision
Add one write tool, `calendar_create_event`, in CDL-29. It is `ASK`: the user approves the exact event first, through the same approval step as sending a reply (CDL-55). It writes to the primary calendar only and accepts no attendees, because inviting people sends them messages. Changing and deleting events stays unavailable.

The event can be prepared automatically. The Daily Brief finds a meeting in an email, checks the values in code, looks for the same meeting in the calendar and shows the prepared event. Creating it still needs one approval. Creating it without asking was rejected: anyone who can send an email could then add events to the calendar.

## Consequences
- Differs from the original brief's permission matrix; this record is the reason. Constitution amended to 2.0.0.
- Needs the wider `calendar.events` scope, requested only from CDL-29, so the user consents again then.
- That scope also permits changes and deletion, so our code must prevent them and a test must prove it.
- Estimated at 3 h, P1. It is fourth in the [cut order](../backlog.md#cut-order).
- Emails are checked when the brief runs, not continuously.
- Update 2026-12-26: CDL-51 (idea) would also prepare the event from the email watch and ask in the chat. The approval stays the same.
- Update 2026-12-30: the event can also be prepared on request in the chat. One card lists up to 5 meetings and its values can be edited. Moving an existing event is allowed by [ADR 0015](0015-move-a-calendar-event-after-approval.md).
- Update 2026-12-30: the owner also wants events that the user describes in the chat without an email (CDL-58). Tool, card and approval stay the same. Only a message that the user typed can start one.
