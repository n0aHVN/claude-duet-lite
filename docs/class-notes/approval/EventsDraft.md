# EventsDraft

[Back to the index](../README.md)

[EventsDraft.java](../../../backend/src/main/java/com/claudeduet/approval/EventsDraft.java) · record, implements `Proposal` (package `approval`)

## 1. Purpose

- Exists to: hold the 1 to 5 events that still need a card.
- Solves: one brief can find several meetings, and the user wants to decide about them at once.

## 2. Responsibilities

1. Hold the events in the order of their start.
2. Remember whether they come from a brief, and whether that brief missed a source.
3. Name for a move the event and its version (`Moved`).
4. Name the card that it corrects, if any (`replaces`).

## 3. Key Methods

| Method | What it does |
|---|---|
| `of()` | One event of a request in the chat |

### Example

```text
fromBrief = true, events = [Alpha (Thu 10:00), Beta (Fri 14:00)]
```

## 4. Dependencies

- Uses: `EventValues`.
- Called by: `BriefWorkflow`, `EventWorkflow`, `OwnEventWorkflow`.
- Collaborates with: `ApprovalService`, which saves it.

## 5. Position in Workflow

- Called when: meetings were found and can be proposed.
- Gets data from: `MeetingProposals`.
- Gives data to: `ApprovalService`.

## 6. Important Notes

- Business rules: never empty and never more than 5.
- Design patterns: value object that refuses a wrong state.
- Things to be careful about: the ID of the source email belongs to each event, not to the card. It is null when the user described the event.

## 7. My Understanding

The list that is put in front of the user, before anybody has ticked anything.
