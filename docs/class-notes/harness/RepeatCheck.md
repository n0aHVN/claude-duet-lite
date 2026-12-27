# RepeatCheck

[Back to the index](../README.md)

[RepeatCheck.java](../../../backend/src/main/java/com/claudeduet/harness/RepeatCheck.java) · class (package `harness`)

## 1. Purpose

- Exists to: notice that an agent goes in circles.
- Solves: a model can ask for the same reads again and again without learning anything.

## 2. Responsibilities

1. Remember which reads were asked for and which of them brought something new.
2. Say whether the next one is a repetition.

## 3. Key Methods

| Method | What it does |
|---|---|
| `isRepetition()` | Whether this read was asked too often without anything new since |
| `asked()` | Remembers a read; returns what to run when it brought something new |

### Example

| Reads | New results | Next read | Repetition? |
|---|---|---|---|
| A, A | only the first | A | yes, the third time |
| A, B | only the first | A | yes, the pattern A, B, A |
| A, B | both | A | no, B brought something new |

## 4. Dependencies

- Uses: nothing.
- Called by: `AgentLoop`.
- Collaborates with: `ReadItems`, which knows what is new.

## 5. Position in Workflow

- Called when: before each read.
- Gets data from: tool name and arguments.
- Gives data to: `AgentLoop`, which ends the run with `NO_PROGRESS`.

## 6. Important Notes

- Business rules: the third time, or A, B, A, and nothing new since the read was asked before.
- Design patterns: value object with a small history.
- Things to be careful about: the order of the arguments does not matter, so they are sorted first.

## 7. My Understanding

It is the friend who says: we have walked past this house before.
