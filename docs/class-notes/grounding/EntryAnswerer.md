# EntryAnswerer

[Back to the index](../README.md)

[EntryAnswerer.java](../../../backend/src/main/java/com/claudeduet/grounding/EntryAnswerer.java) · class (package `grounding`)

## 1. Purpose

- Exists to: let the model answer from given entries and check the answer.
- Solves: a direct lookup and an answer from the conversation need exactly the same rules.

## 2. Responsibilities

1. Call the prompt `lookup-answer`.
2. Refuse an answer without a source or with a source that was not given.
3. Write the source lines.

## 3. Key Methods

| Method | What it does |
|---|---|
| `answer()` | The checked answer, or null when the model gave none twice |
| `Answer.claim()`, `Answer.proven()` | What the answer claims and how many of its sources are real, for `CompletionCheck` |
| `Answer.withSources()` | The text for the user with its source lines |
| `Answer.evidence()` | The rows to save, in the order in which the answer names them |

### Example

Entries: `gmail:18f2a`. The model answers:

```json
{ "status": "answered", "answer": "Lan sent it.", "source_ids": ["gmail:18f2a"] }
```

```text
withSources() → Lan sent it.

                Sources:
                - Email from Lan <lan@example.com>, "Budget", 2026-12-25 08:30
```

| Refused | Why |
|---|---|
| `"source_ids": ["gmail:9"]` | names an entry that was not given |
| `"source_ids": []` with `answered` | names no source |
| `not_found` with an answer | contradicts itself |

## 4. Dependencies

- Uses: `CheckedCall`, the prompt `lookup-answer`.
- Called by: `DirectLookup`, `ContextAnswer`.
- Collaborates with: `FoundEntries`, which knows the IDs and the source lines.

## 5. Position in Workflow

- Called when: entries were read or loaded.
- Gets data from: `FoundEntries` and the request.
- Gives data to: the reply and the table `evidence`.

## 6. Important Notes

- Business rules: the model never writes a source line.
- Design patterns: extracted collaborator.
- Things to be careful about: it can check that a source exists, not that the answer is a correct reading of it.

## 7. My Understanding

It is the examiner: an answer only counts when it points at something on the table.
