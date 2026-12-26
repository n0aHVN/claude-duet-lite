# KnownItem

[Back to the index](../README.md)

[KnownItem.java](../../../backend/src/main/java/com/claudeduet/conversation/KnownItem.java) · record (package `conversation`)

## 1. Purpose

- Exists to: tie a label such as `S1` to one email or event that an earlier reply named.
- Solves: the model can point at an item without seeing or copying an ID of Google.

## 2. Responsibilities

1. Hold the label, the saved details and one line that describes the item.

## 3. Key Methods

| Method | What it does |
|---|---|
| `label()` | `S1` |
| `evidence()` | The saved details |
| `line()` | The text for the prompt |

### Example

```text
label     S1
evidence  GMAIL, sender Lan, subject "Budget", sent 2026-12-25T01:30Z, read 2026-12-25T09:00Z
line      S1 Email from Lan <lan@example.com>, "Budget", 2026-12-25 08:30 (read 2026-12-25 16:00)
```

## 4. Dependencies

- Uses: `Evidence`.
- Called by: `ConversationContext`.
- Collaborates with: `PolicyEngine`, which checks that a detail is saved, and `ContextAnswer`, which answers from it.

## 5. Position in Workflow

- Called when: a context is built.
- Gets data from: the table `evidence`.
- Gives data to: the prompt and the policy.

## 6. Important Notes

- Business rules: a label is only valid for one message.
- Design patterns: value object.
- Things to be careful about: its text is written by other people, so `toString()` shows only the label.

## 7. My Understanding

It is a name tag on something the app has already read.
