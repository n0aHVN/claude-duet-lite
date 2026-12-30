# OwnEventReader

[Back to the index](../README.md)

[OwnEventReader.java](../../../backend/src/main/java/com/claudeduet/workflows/OwnEventReader.java) · `@Component` (package `workflows`)

## 1. Purpose

- Exists to: read the events that the user describes in the chat.
- Solves: the model understands "lunch with Nam on Friday at 12", but can make up a day or a name. So code keeps a value only when its words stand in what the user typed.

## 2. Responsibilities

1. Make one call with the prompt `own-event-reading/v1`, with only the messages of the user and the events on their waiting card.
2. Check labels, dates and times, with one correction.
3. Drop values and title words that the user did not write.
4. Count "today", "tomorrow" and a weekday alone in code, also in Vietnamese.
5. Tell a new event from a correction of a waiting one.

## 3. Key Methods

| Method | What it does |
|---|---|
| `read()` | The events of the newest message; empty after two wrong answers |
| `described()` | Keeps or drops each value of one event |
| `date()` | The day; code counts the simple cases itself |
| `title()` | The name, without words that the user did not write |

### Example

Tuesday 29/12, "Add lunch on Friday at 12:00 to my calendar":

```text
Described[changes null, title Lunch, date 2027-01-01, start 12:00, end null, kind SINGLE]
```

Then "make it 13:00 instead", while the card waits:

```text
Described[changes W1, title null, date null, start 13:00, end null, kind SINGLE]
```

## 4. Dependencies

- Uses: `CheckedCall`, `PromptTemplate`, `EventRules`, `TitleWords`, and the word checks of `MeetingReader`.
- Called by: `OwnEventWorkflow`.
- Collaborates with: `MeetingProposals`, which decides what can be on the card.

## 5. Position in Workflow

- Called when: `OwnEventWorkflow` runs.
- Gets data from: messages of the user, and the waiting events that they described.
- Gives data to: `OwnEventWorkflow`.

## 6. Important Notes

- Business rules: null means "not said"; for a correction the old value then stays.
- Design patterns: structured output; grounding by code.
- Things to be careful about: "next Sunday" is left to the model, which may mean the coming one. `toString()` shows no content.

## 7. My Understanding

It takes dictation, and writes down only what was really said.
