# EmailRanker

[Back to the index](../README.md)

[EmailRanker.java](../../../backend/src/main/java/com/claudeduet/workflows/EmailRanker.java) · `@Component`

## 1. Purpose

- Exists to: let the model rank emails as high, normal or low.
- Solves: "urgent" in a subject says little; the model has to read the email with a written rubric.

## 2. Responsibilities

1. Ask the model once for all new emails.
2. Check that each email is there once, that high and normal ones have a real quote, and that suspicious ones are low.
3. Say which version of the rubric a ranking belongs to.

## 3. Key Methods

| Method | What it does |
|---|---|
| `rank()` | Rankings by label, or empty after two invalid answers |
| `version()` | 12 characters that change with the rubric or the prompt |

### Example

```text
model: { "label": "E1", "quote": "send the plan before 17:00", "reason": "Lan needs it today.", "priority": "high" }
code:  the quote is in the text at 14, length 26 → Ranking[HIGH, …, 14, 26]
model: { "label": "E1", "quote": "before 18:00", … }
code:  not in the text → the answer goes back once
```

## 4. Dependencies

- Uses: `CheckedCall`, `Passages`, the prompt `email-ranking`.
- Called by: `EmailPriorities`, `PriorityCases`.
- Collaborates with: `KeptEmails`, through `EmailPriorities`, which keeps the rankings.

## 5. Position in Workflow

- Called when: the stage `rank`, only when there are emails without a ranking of today.
- Gets data from: the rubric of the Skill `morning-brief` and the texts of the emails.
- Gives data to: `KeptEmails` and `BriefWriter`.

## 6. Important Notes

- Business rules: in doubt the lower priority, with `uncertain`.
- Design patterns: model proposes, code checks.
- Things to be careful about: the older prompt `email-analysis` is only for the evaluation.

## 7. My Understanding

It sorts the post into three trays and has to underline the sentence that made it choose the tray.
