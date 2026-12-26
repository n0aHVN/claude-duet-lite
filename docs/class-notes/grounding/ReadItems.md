# ReadItems

[Back to the index](../README.md)

[ReadItems.java](../../../backend/src/main/java/com/claudeduet/grounding/ReadItems.java) · class (package `grounding`)

## 1. Purpose

- Exists to: know every email and event that one run of the agent has seen.
- Solves: the model must be able to point at an item without ever seeing or inventing an ID of Google.

## 2. Responsibilities

1. Give each item one label for the whole run, also those that the conversation already knows.
2. Turn a label back into the ID of the email.
3. Say whether a read brought something new.
4. Write the source lines and the rows for `Evidence`.

## 3. Key Methods

| Method | What it does |
|---|---|
| `add()` | Takes over the result of a read and returns it for the model, with labels |
| `emailId()` | The ID of an email by its label, or empty |
| `sources()` | The source lines for some labels |
| `evidence()` | The rows to save for them |

### Example

The conversation knows `S1`. A search then finds that email again and one more:

```text
add(search result) → items: [ { "label": "S1", "subject": "Budget", … }, { "label": "S2", "subject": "Your account", … } ]
emailId("S2")      → 18f2b
emailId("S9")      → empty, so the read is refused
sources(["S2"])    → - Email from Shop <shop@example.com>, "Your account", 2026-12-20 10:15
```

## 4. Dependencies

- Uses: `FoundEntries`, `KnownItem`.
- Called by: `AgentLoop`.
- Collaborates with: `Evidence`.

## 5. Position in Workflow

- Called when: a read has a result, and at the end for the sources.
- Gets data from: `ToolExecutor` and the conversation.
- Gives data to: the model, the reply and the table `evidence`.

## 6. Important Notes

- Business rules: only an item of this list can be a source.
- Design patterns: registry.
- Things to be careful about: an email counts as new again when it is opened for the first time, because only then its text is known.

## 7. My Understanding

It is the numbered evidence bag of a detective: everything gets a number once, and the report may only use these numbers.
