# InvalidContentException

[Back to the index](../README.md)

[InvalidContentException.java](../../../backend/src/main/java/com/claudeduet/approval/InvalidContentException.java) · exception (package `approval`)

## 1. Purpose

- Exists to: say that a text or subject cannot be sent.
- Solves: the card must stay open so that the user can correct it.

## 2. Responsibilities

1. Carry the code `INVALID_TEXT` or `INVALID_SUBJECT`.

## 3. Key Methods

| Method | What it does |
|---|---|
| `getMessage()` | The code, never the content |

### Example

```text
Text " "  →  400 { "code": "INVALID_TEXT" }, and the card still waits
```

## 4. Dependencies

- Uses: nothing.
- Called by: `EmailSender` throws it.
- Collaborates with: `ApprovalController`, which answers 400.

## 5. Position in Workflow

- Called when: the button is pressed with a text that is empty or too long.
- Gets data from: `EmailSender`.
- Gives data to: the page.

## 6. Important Notes

- Business rules: nothing was decided and nothing was sent.
- Design patterns: exception with a code.
- Things to be careful about: never put the refused text into the message.

## 7. My Understanding

It is the clerk who hands the form back: please fill this in again.
