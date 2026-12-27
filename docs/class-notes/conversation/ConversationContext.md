# ConversationContext

[Back to the index](../README.md)

[ConversationContext.java](../../../backend/src/main/java/com/claudeduet/conversation/ConversationContext.java) · record (package `conversation`)

## 1. Purpose

- Exists to: hold what one message may refer to.
- Solves: the model needs short labels and text; code needs the real emails and events behind the labels.

## 2. Responsibilities

1. Hold the exchanges, oldest first, and whether the last reply was a question.
2. Give every known email or event one label: `S1`, `S2` and so on.
3. Write the text for the prompts.
4. Find the items for the labels that the model names.

## 3. Key Methods

| Method | What it does |
|---|---|
| `of()` | Labels the items of the given exchanges |
| `NEW` | The context of a message that starts something new |
| `messages()` | The exchanges as text, with the sources of each reply but without labels |
| `messagesWithItems()` | The same with the items of each reply |
| `find()` | The items for a list of labels |

### Example

`messagesWithItems()`:

```text
User: What is my latest email?
Assistant: It is about the budget.
Items: S1 Email from Lan <lan@example.com>, "Budget", 2026-12-25 08:30 (read 2026-12-25 16:00)
```

```text
find(["S1"])  → [ KnownItem S1 ]
```

## 4. Dependencies

- Uses: `KnownItem`, `Evidence`.
- Called by: `RunService`, `RequestAnalyzer`, the evaluation.
- Collaborates with: `ConversationService`, which chooses the exchanges.

## 5. Position in Workflow

- Called when: a message has been received and before the model describes it.
- Gets data from: the database, through `ConversationService`.
- Gives data to: the prompts `request-analysis`, `lookup-arguments` and `lookup-answer`.

## 6. Important Notes

- Business rules: an email that two replies name keeps one label, otherwise "Who sent it?" would have two candidates. At most the newest 30 items get a label.
- Design patterns: immutable value object.
- Things to be careful about: earlier replies can hold text from emails. They are data and are escaped like all values of a prompt.

## 7. My Understanding

It is the short memory of the conversation, with name tags on the emails and events in it.
