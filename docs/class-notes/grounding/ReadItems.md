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
4. Find the words that the model copied from an opened email.
5. Write the rows for `Evidence`.
6. Show a worker everything it has read.

## 3. Key Methods

| Method | What it does |
|---|---|
| `add()` | Takes over the result of a read and returns it for the model, with labels |
| `news()` | How many reads so far showed something new |
| `emailId()` | The ID of an email by its label, or empty |
| `isOpened()` | Whether an answer with this email needs a quote |
| `find()` | Where the copied words are in the opened email, or empty |
| `evidence()` | The rows to save for them, or one row at a chosen position |
| `details()`, `detail()` | All details of one item without its text, or one of them |
| `view()` | All items with the beginning of each opened email |

### Example

The conversation knows `S1`. A search then finds that email again and one more:

```text
add(search result) → items: [ { "label": "S1", "subject": "Budget", … }, { "label": "S2", "subject": "Your account", … } ]
emailId("S2")      → 18f2b
emailId("S9")      → empty, so the read is refused
find("S2", "account name is lan_92") → start 5, length 22, after S2 was opened
```

## 4. Dependencies

- Uses: `FoundEntries`, `KnownItem`, `Passages`.
- Called by: `AgentLoop`, `Worker`, `FindingCheck`, `FindingPairs`, `ReviewText`.
- Collaborates with: `Evidence`.

## 5. Position in Workflow

- Called when: a read has a result, and at the end for the sources.
- Gets data from: `ToolExecutor` and the conversation.
- Gives data to: the model, the reply and the table `evidence`.

## 6. Important Notes

- Business rules: only an item of this list can be a source. Each worker has its own list, so it cannot cite what the other one read.
- Design patterns: registry.
- Things to be careful about: an email counts as new again when it is opened for the first time, because only then its text is known.

## 7. My Understanding

It is the numbered evidence bag of a detective: everything gets a number once, and the report may only use these numbers.
