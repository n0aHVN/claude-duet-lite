# TypedAddresses

[Back to the index](../README.md)

[TypedAddresses.java](../../../backend/src/main/java/com/claudeduet/workflows/TypedAddresses.java) · `@Component` (package `workflows`)

## 1. Purpose

- Exists to: select the recipient of a new email from what the user typed in this conversation.
- Solves: a model could be tricked by an email into sending to somebody else. So code selects the address, and only from the user's own messages.

## 2. Responsibilities

1. Find the addresses in the messages of the user.
2. Select exactly one, or say that the app must ask.
3. Check again before the sending that the address was typed.

## 3. Key Methods

| Method | What it does |
|---|---|
| `select()` | One address, or none with the hint that several could be meant |
| `isTyped()` | Whether an address stands in a message of the user in this conversation |
| `isQuestion()` | Whether the app answered a message with a question |

### Example

| What the user wrote | Result |
|---|---|
| "Write to lan@example.com …" | `lan@example.com` |
| "Write to lan@example.com and minh@example.com" | ask which one |
| "Write to lan@example" | ask for the full address |
| "Write to Lan again", with `lan@example.com` typed earlier | `lan@example.com` |
| "Write to Lan", no address typed before | ask for the address |
| "make it shorter", while a card waits | the address of the card |

## 4. Dependencies

- Uses: `RunRepository`, `OutgoingMessage.isAddress()`.
- Called by: `NewEmailWorkflow`, `EmailSender`.
- Collaborates with: `NewEmailWriter`, which gives only the name of a person.

## 5. Position in Workflow

- Called when: the text was written, and again when Approve is pressed.
- Gets data from: the messages of the conversation, at most the 50 newest.
- Gives data to: `NewEmailWorkflow`: the address for the card.

## 6. Important Notes

- Business rules: messages of the app are skipped. The newest message with an address counts. A name counts only when the user wrote it. An address in an email, an event or an answer of the app never counts.
- Design patterns: pure rules on text, without a model.
- Things to be careful about: a name with one or two letters must be a whole part of the address, or "An" would fit "lan". Accents and `đ` do not count.

## 7. My Understanding

It looks only into the user's own notebook to find an address. What strangers write is never in that notebook.
