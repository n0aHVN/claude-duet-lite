# SourceResponse

[Back to the index](../README.md)

[SourceResponse.java](../../../backend/src/main/java/com/claudeduet/api/SourceResponse.java)

## 1. Purpose

- Exists to: tell the page which sources a reply has.
- Solves: the list is the same after an answer and after a reload.

## 2. Responsibilities

1. Give each source its number, its kind and one line.

## 3. Key Methods

| Method | What it does |
|---|---|
| `of()` | The list for one run |

### Example

```json
{ "position": 1, "type": "GMAIL", "line": "Email from Lan <lan@example.com>, \"Budget\", 2026-12-25 08:30" }
```

## 4. Dependencies

- Uses: `Evidence`, `FoundEntries`.
- Called by: `RunController`, `ConversationController`.
- Collaborates with: `SourceController`, which opens a source by its position.

## 5. Position in Workflow

- Called when: a reply goes to the page.
- Gets data from: `RunService.Result`.
- Gives data to: the chat page.

## 6. Important Notes

- Business rules: the line says when the source was read if that was before this run.
- Design patterns: DTO.
- Things to be careful about: it holds no text of an email.

## 7. My Understanding

It is the list of references below an article. The details come when I click.
