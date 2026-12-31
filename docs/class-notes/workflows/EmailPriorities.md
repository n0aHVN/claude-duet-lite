# EmailPriorities

[Back to the index](../README.md)

[EmailPriorities.java](../../../backend/src/main/java/com/claudeduet/workflows/EmailPriorities.java) · `@Component`

## 1. Purpose

- Exists to: find the priority of emails: the kept one, or a new one from the model.
- Solves: the daily brief and the email watch judge by the same rules, and no email is judged twice a day.

## 2. Responsibilities

1. Read the rules from the Skill.
2. Open the emails whose text is needed.
3. Let `EmailRanker` rank those without a priority, and keep the result.

## 3. Key Methods

| Method | What it does |
|---|---|
| `rules()` | Rubric and its version, which changes every day |
| `open()` | Adds kept priorities and texts; a deleted email is left out |
| `rank()` | One question to the model for all emails without a priority; empty after two invalid answers |
| `unranked()` | Emails without a priority |

### Example

```text
open:  E1 kept LOW → not opened,  E2 unknown → opened
rank:  only E2 goes to the model, E1 keeps LOW
```

## 4. Dependencies

- Uses: `EmailRanker`, `KeptEmails`.
- Called by: `BriefWorkflow`, `EmailWatch`.
- Collaborates with: `SkillSession` (rubric of `morning-brief`), `BriefFacts.Mail`.

## 5. Position in Workflow

- Called when: the stage `rank` of a brief, and step 2 of a check.
- Gets data from: Gmail through the caller, and the table `email`.
- Gives data to: `BriefWorkflow`, `EmailWatch`.

## 6. Important Notes

- Business rules: a priority from a preview is not kept, because the whole text can change it.
- Design patterns: facade over ranking and keeping.
- Things to be careful about: it does not call Gmail itself: the caller passes in how an email is opened, so that each caller keeps its own permission.

## 7. My Understanding

It is the shared judge: it looks in its notes first and asks only about the new cases.
