# FoundEntries

[Back to the index](../README.md)

[FoundEntries.java](../../../backend/src/main/java/com/claudeduet/grounding/FoundEntries.java) · final class (package `grounding`)

## 1. Purpose

- Exists to: hold the emails or events that one tool call found, ready for the model and for the user.
- Solves: the model needs short data with local times, and the user needs source lines that no model wrote.

## 2. Responsibilities

1. Turn the entries into JSON for a prompt, without fields that help no answer.
2. Convert all times to the user's time zone.
3. Know the IDs that an answer may name.
4. Write one source line for an ID.

## 3. Key Methods

| Method | What it does |
|---|---|
| `of()` | Reads the content of a successful `ToolResult` |
| `forModel()` | The entries as JSON text for a prompt |
| `ids()` | The IDs that were really read |
| `sourceLine()` | For example `Email from Lan, "Budget", 2026-12-25 08:30` |

### Example

`forModel()` for one email. The tool gave the time as `2026-12-25T01:30:00Z`:

```json
[ {
  "id": "gmail:18f2a",
  "unread": true,
  "date": "2026-12-25 08:30",
  "sender": "Lan <lan@example.com>",
  "subject": "Budget",
  "excerpt": "Can you approve the budget today?",
  "missing_fields": []
} ]
```

```text
ids()                     → [gmail:18f2a]
sourceLine("gmail:18f2a") → Email from Lan <lan@example.com>, "Budget", 2026-12-25 08:30
toString()                → FoundEntries[1]
```

## 4. Dependencies

- Uses: the JSON of a tool result, a time zone.
- Called by: `DirectLookup`. The agent of CDL-15 will need it too.
- Collaborates with: `EvidenceRecord`, whose JSON form it reads.

## 5. Position in Workflow

- Called when: the tool call is over and before the model answers.
- Gets data from: `ToolExecutor`, as a `ToolResult`.
- Gives data to: the prompt `lookup-answer`, and the reply for the user.

## 6. Important Notes

- Business rules: a missing subject or title is named as missing, never filled in.
- Design patterns: immutable value object; view of another object.
- Things to be careful about: subjects and senders were written by other people. They are safe in a source line only because it is plain text on one line. Google gives the end of a whole-day event as the day after it, so one day is taken off.

## 7. My Understanding

It is the folder of evidence for one question. The model gets a copy to read, and the program uses the original to write down where the answer comes from.
