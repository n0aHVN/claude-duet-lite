# PriorityCases

[Back to the index](../README.md)

[PriorityCases.java](../../../backend/src/main/java/com/claudeduet/evaluation/PriorityCases.java) · program with `main`

## 1. Purpose

- Exists to: measure how well the model ranks emails.
- Solves: "the ranking looks good" is no evidence; ten emails with a known priority are.

## 2. Responsibilities

1. Rank the ten made-up emails in one call, as the daily brief does.
2. Compare each ranking with its label.
3. Write `report.log`.

## 3. Key Methods

| Method | What it does |
|---|---|
| `main()` | Starts it from the command line |
| `run()` | Ranks, writes the report and returns the number of right ones |

### Example

```text
right  password: low, suspicious
       ranked low, suspicious: The email asks for a password …
WRONG  not-clear: normal, uncertain
       ranked low, uncertain: The message is vague …

right priority: 9 of 10
```

## 4. Dependencies

- Uses: `EmailRanker`, `BriefFacts`, the rubric of the Skill `morning-brief`, `OpenRouterClient`.
- Called by: a person, from the command line.
- Collaborates with: `evaluation/email-priority`.

## 5. Position in Workflow

- Called when: the rubric, the prompt or the model changes; never by the app.
- Gets data from: `cases.json`.
- Gives data to: `report.log`.

## 6. Important Notes

- Business rules: only the priority decides right or wrong; `uncertain` and `suspicious` are shown for reading.
- Design patterns: batch program.
- Things to be careful about: five emails are marked as examples for a prompt (CDL-34). Once a prompt holds them, only the
  other five measure it.

## 7. My Understanding

It is a small exam for the ranking, with the answer key next to it.
