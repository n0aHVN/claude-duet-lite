# BriefWriter

[Back to the index](../README.md)

[BriefWriter.java](../../../backend/src/main/java/com/claudeduet/workflows/BriefWriter.java) · `@Component`

## 1. Purpose

- Exists to: let the model write the sentences of the brief.
- Solves: code can sort and count, but not say in one sentence what matters today.

## 2. Responsibilities

1. Ask the model for the sentence about the day, one line for each email, notes on meetings and next actions.
2. Check the labels, the number of actions and the length of each text.
3. Remove labels from sentences and drop notes that connect nothing.

## 3. Key Methods

| Method | What it does |
|---|---|
| `write()` | The checked text parts, or empty after two invalid answers |

### Example

```text
model: { "today": "Two meetings overlap.", "emails": [{ "label": "E1", "line": "Send the plan [E1]." }], … }
code:  "Send the plan."                      the label is removed
model: next action about M1, which is over   → the answer goes back once
```

## 4. Dependencies

- Uses: `CheckedCall`, the prompt `brief-writing`.
- Called by: `BriefWorkflow`.
- Collaborates with: `BriefText`, which adds everything else.

## 5. Position in Workflow

- Called when: the stage `write`.
- Gets data from: `BriefFacts`, the rankings and the text of the Skill.
- Gives data to: `BriefText`.

## 6. Important Notes

- Business rules: at most five actions, none about a meeting that is over.
- Design patterns: model proposes, code checks.
- Things to be careful about: a time inside a sentence comes from the model; the times in the list of meetings come from code.

## 7. My Understanding

It is the writer who may only fill in the empty lines of a form that somebody else has printed.
