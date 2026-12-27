# EvidencePassage

[Back to the index](../README.md)

[EvidencePassage.java](../../../backend/src/main/java/com/claudeduet/persistence/EvidencePassage.java)

## 1. Purpose

- Exists to: remember where in an email the words are that an answer is based on.
- Solves: the user can check the answer later, without the words being copied into this table.

## 2. Responsibilities

1. Hold the run, the number of the source, and start and length of the passage.

## 3. Key Methods

| Method | What it does |
|---|---|
| `getKey()` | Run, position of the source, start |
| `getLength()` | How many characters |

### Example

| run_id | position | start | length |
|---|---|---|---|
| r1 | 1 | 500 | 100 |

The answer of `r1` is based on the characters 500 to 600 of its source 1.

## 4. Dependencies

- Uses: the table `evidence_passage`.
- Called by: `AgentLoop`, `BriefWorkflow`, `RunService`, `SourceController`.
- Collaborates with: `Evidence`; a deleted source deletes its passages.

## 5. Position in Workflow

- Called when: a run ends, and when the user opens a source.
- Gets data from: `Passages`.
- Gives data to: `SourceController`.

## 6. Important Notes

- Business rules: a source without a row was used only by its preview or its details.
- Design patterns: JPA entity with a composite key.
- Things to be careful about: the place counts in the text as the tool returns it. When the way of reading an email changes, old places can be wrong.

## 7. My Understanding

It is a bookmark: it says the page and the line, but not what is written there.
