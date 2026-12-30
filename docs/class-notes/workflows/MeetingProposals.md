# MeetingProposals

[Back to the index](../README.md)

[MeetingProposals.java](../../../backend/src/main/java/com/claudeduet/workflows/MeetingProposals.java) · `@Component` (package `workflows`)

## 1. Purpose

- Exists to: decide without a model which meetings go on a card, and what is said about the others.
- Solves: the calendar, the clock and earlier decisions of the user decide, not the wording of an email.

## 2. Responsibilities

1. Join emails about one meeting; the newest counts.
2. Leave out what the user denied before.
3. Set a missing end to 60 minutes.
4. Look in the calendar for the same meeting and overlaps.
5. For a moved meeting let `EventToMove` find the event; it keeps its title and length.
6. Choose at most 5 events.

## 3. Key Methods

| Method | What it does |
|---|---|
| `prepare()` | The events for the card and a note for each other meeting |
| `newest()` | One meeting from several emails |
| `kind()` | Why a meeting cannot be proposed |

### Example

| Meeting | Result |
|---|---|
| Thu 10:00, not in the calendar | on the card |
| Thu 10:00, in the calendar | note `ALREADY_THERE` |
| "next week" | note `UNCLEAR` |
| moved to Fri 14:00, one event fits | on the card as a move |
| moved, several events fit | note `SEVERAL` |
| moved, but the event has guests | note `MOVED`, with both times |
| a sixth meeting | note `MORE` |

## 4. Dependencies

- Uses: `ApprovalService`, `EventCalendar`, `EventToMove`, `EventRules`, `SameMeeting`.
- Called by: `BriefWorkflow`, `EventWorkflow`, `OwnEventWorkflow`.
- Collaborates with: `EventText`, which turns notes into sentences.

## 5. Position in Workflow

- Called when: after `MeetingReader`.
- Gets data from: `MeetingReader` and the calendar.
- Gives data to: the workflow: `EventsDraft` and notes.

## 6. Important Notes

- Business rules: when the calendar cannot be read, nothing is proposed.
- Design patterns: pure decision with one read per day.
- Things to be careful about: the description is written by code; of the email it holds only subject, sender and date. For an event of the user it says "From your message in the chat".

## 7. My Understanding

An assistant who checks the calendar before saying "shall I add this?".
