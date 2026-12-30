# OutgoingMessage

[Back to the index](../../README.md)

[OutgoingMessage.java](../../../../backend/src/main/java/com/claudeduet/connectors/gmail/OutgoingMessage.java) · final class (package `connectors.gmail`)

## 1. Purpose

- Exists to: build the plain text email that Gmail sends, and read an address from a header.
- Solves: a line break inside a subject or address could add a second recipient.

## 2. Responsibilities

1. Accept only one plain address.
2. Write the headers, with Vietnamese subjects encoded.
3. Mark the email with the ID of its approval.

## 3. Key Methods

| Method | What it does |
|---|---|
| `address()` | Name and address of a `From` header; empty when it is not exactly one address |
| `isAddress()` | Whether a text is one plain address |
| `raw()` | The whole email as Gmail takes it |

### Example

```text
"Lan <lan@example.com>"               → Address("Lan", "lan@example.com")
"a@example.com, b@example.com"        → empty
subject "Hi\r\nBcc: eve@example.com"  → INVALID_ARGUMENTS
```

## 4. Dependencies

- Uses: `ConnectorException`.
- Called by: `GmailConnector`, `ReplyWorkflow`, `TypedAddresses`, `ToolDefinitions`.
- Collaborates with: `EmailSender`, which looks for the mark later.

## 5. Position in Workflow

- Called when: a recipient is taken from an email, and just before the sending.
- Gets data from: headers of the answered email and the approved content.
- Gives data to: `GmailConnector`.

## 6. Important Notes

- Business rules: one recipient; no copy, no attachment, no HTML.
- Design patterns: builder; strict parser.
- Things to be careful about: addresses with letters outside ASCII are refused, because look-alike letters could hide another domain.

## 7. My Understanding

It is the typist who writes exactly one name on the envelope.
