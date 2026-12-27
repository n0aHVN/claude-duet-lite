# BriefText

[Back to the index](../README.md)

[BriefText.java](../../../backend/src/main/java/com/claudeduet/workflows/BriefText.java)

## 1. Purpose

- Exists to: put the brief together as the text that the user reads.
- Solves: headings, times and source numbers must be right every time, so code writes them.

## 2. Responsibilities

1. Write the sections in the right order, in English or Vietnamese.
2. Number each source when the text names it for the first time.
3. Say what was not read, and how many emails have low priority.

## 3. Key Methods

| Method | What it does |
|---|---|
| `toString()` | The text without the list of sources |
| `sources()` | Source IDs in the order of their numbers |
| `shown()` | High emails first, then normal |

### Example

```text
Emails that need you
- "Plan" from Lan <lan@example.com>: Send the plan. [2]
sources() → ["calendar:e1", "gmail:m1"], so [2] is the email of Lan
```

## 4. Dependencies

- Uses: `BriefFacts`, `BriefWriter.Written`.
- Called by: `BriefWorkflow`.
- Collaborates with: `FoundEntries`, which writes the source lines.

## 5. Position in Workflow

- Called when: the stage `check`.
- Gets data from: all stages before it.
- Gives data to: the reply of the run and the evidence rows.

## 6. Important Notes

- Business rules: another language than Vietnamese gets English headings.
- Design patterns: builder.
- Things to be careful about: the number of a source is also the `position` of its evidence row.

## 7. My Understanding

It is the printed form: fixed headings and numbers, with the sentences of the writer filled in.
