# ApprovalController

[Back to the index](../README.md)

[ApprovalController.java](../../../backend/src/main/java/com/claudeduet/api/ApprovalController.java) · `@RestController` (package `api`)

## 1. Purpose

- Exists to: take the two buttons of a card.
- Solves: sending must start only with a click of the signed-in user, never from a chat message or a model.

## 2. Responsibilities

1. Pass text and subject from the screen to `EmailSender`.
2. Pass a denial to `ApprovalService`.
3. Turn errors into short codes.

## 3. Key Methods

| Method | What it does |
|---|---|
| `approve()` | `POST /api/approvals/{id}/approve`; answers after the result is known |
| `deny()` | `POST /api/approvals/{id}/deny` |

### Example

```text
POST /api/approvals/5c1e…/approve   { "text": "I can join at 22:15." }
200  { "state": "SENT", "recipient": "lan@example.com", … }
```

## 4. Dependencies

- Uses: `EmailSender`, `ApprovalService`, `RunRepository`, `EvidenceRepository`.
- Called by: the chat page, on the server side of Next.js.
- Collaborates with: `SecurityConfig`: session and CSRF token.

## 5. Position in Workflow

- Called when: the user presses a button.
- Gets data from: the page.
- Gives data to: the page: a `CardResponse`.

## 6. Important Notes

- Business rules: a card of another user gives the same 404 as an unknown one.
- Design patterns: thin controller.
- Things to be careful about: the standard error of Spring can repeat the text, so only a code is returned.

## 7. My Understanding

It is the only doorbell of the courier.
