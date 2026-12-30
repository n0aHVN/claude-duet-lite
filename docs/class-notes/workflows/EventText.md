# EventText

[Back to the index](../README.md)

[EventText.java](../../../backend/src/main/java/com/claudeduet/workflows/EventText.java) · `enum` (package `workflows`)

## 1. Purpose

- Exists to: hold every sentence about meetings, in English and Vietnamese.
- Solves: a model could promise something that did not happen. Fixed sentences cannot.

## 2. Responsibilities

1. Give the heading and the lines below a brief.
2. Turn a note into one or two sentences.

## 3. Key Methods

| Method | What it does |
|---|---|
| `of()` | The language of the brief |
| `line()` | The sentence for one note |
| `asksWhich()` | True when the last answer asked which event is moved |

### Example

```text
UNCLEAR, no start: What time does "Alpha" start on Thursday 31/12/2026? The email gives no clear start. …
SEVERAL: names the fitting events and ends with "Which one is it?"
CANCELLED: "Alpha" is cancelled. I never delete events, so please remove it …
```

## 4. Dependencies

- Uses: `MeetingProposals.Note`.
- Called by: `BriefWorkflow`, `EventWorkflow`.
- Collaborates with: `BriefText`, which writes the rest of the brief.

## 5. Position in Workflow

- Called when: a brief or a request found meetings.
- Gets data from: `MeetingProposals`.
- Gives data to: the reply that the user reads.

## 6. Important Notes

- Business rules: only titles come from an email.
- Design patterns: enum with data.
- Things to be careful about: both languages need the same placeholders in an order that `line()` fills.

## 7. My Understanding

A phrase book with two columns.
