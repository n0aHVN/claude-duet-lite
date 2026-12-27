# SourceController

[Back to the index](../README.md)

[SourceController.java](../../../backend/src/main/java/com/claudeduet/api/SourceController.java)

## 1. Purpose

- Exists to: open one source of a reply.
- Solves: the user sees the exact words behind an answer without searching in Gmail.

## 2. Responsibilities

1. Check that the run belongs to the user and has this source.
2. Read the email again through the tool.
3. Cut out the passages, or give the preview.
4. Say when the email is gone or cannot be read.

## 3. Key Methods

| Method | What it does |
|---|---|
| `open()` | `GET /api/runs/{runId}/evidence/{position}` |
| `shown()` | The passages, or the preview when none is saved |
| `notFound()` | The same 404 for an unknown source and for one of another user |

### Example

`GET /api/runs/6f1c…/evidence/1`

```json
{ "type": "GMAIL", "sender": "Lan <lan@example.com>", "subject": "Alpha", "text": ["The review is moved to 15:00"],
  "textState": "SHOWN", "gmailUrl": "https://mail.google.com/mail/#all/18f2a" }
```

| Case | Result |
|---|---|
| The email was deleted | `textState` `GONE`, no text, no link |
| Google does not answer | `UNAVAILABLE` |
| An event | `NONE`, with title and times |
| The run of another user | 404 `SOURCE_NOT_FOUND` |

## 4. Dependencies

- Uses: `RunRepository`, `EvidenceRepository`, `EvidencePassageRepository`, `KeptEmails`, `ToolExecutor`.
- Called by: the chat page, through `openSource` in `frontend/lib/api.ts`.
- Collaborates with: `SecurityConfig`.

## 5. Position in Workflow

- Called when: the user clicks a source.
- Gets data from: the saved places and Gmail.
- Gives data to: the chat page.

## 6. Important Notes

- Business rules: only the passage is shown, not the text around it. No model is called.
- Design patterns: REST controller.
- Things to be careful about: the email is read each time, so a deleted email is not shown from the kept copy.

## 7. My Understanding

It opens the book at the bookmark and shows only the marked sentence.
