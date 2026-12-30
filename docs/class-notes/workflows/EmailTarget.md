# EmailTarget

[Back to the index](../README.md)

[EmailTarget.java](../../../backend/src/main/java/com/claudeduet/workflows/EmailTarget.java) · `@Component` (package `workflows`)

## 1. Purpose

- Exists to: find and open the one email that a request is about, or ask which one is meant.
- Solves: a reply and an event from an email need the same search. In one place it is written and tested once.

## 2. Responsibilities

1. Take the email that the conversation names, then the one of the waiting card, then search.
2. For an event: when the conversation leaves several emails, take the one whose subject or sender the request names. When the last reply is about another email, look at the earlier ones of the conversation.
3. Ask when several emails still fit.
4. Open the email.

## 3. Key Methods

| Method | What it does |
|---|---|
| `find()` | An email, or how the run ends without one |
| `open()` | Its text and its source, or how the run ends |

### Example

| Request | Result |
|---|---|
| "Add it to my calendar", after an answer about one email | this email |
| "Add the Omega meeting to my calendar", after a brief with 9 emails | the one with "Omega" in its subject |
| "Reply to Lan", one email of Lan | this email |
| "Reply to Lan", three emails of Lan | "Which email do you want to answer?" |

## 4. Dependencies

- Uses: `SearchValues`, `ToolExecutor`, `KeptEmails`.
- Called by: `ReplyWorkflow`, `EventWorkflow`.
- Collaborates with: `Wording`, the words of each workflow.

## 5. Position in Workflow

- Called when: a workflow needs exactly one email.
- Gets data from: the conversation and Gmail.
- Gives data to: the workflow.

## 6. Important Notes

- Business rules: it never guesses between several emails. Words of the request do not select the email of a reply, because the text of the reply could match one by chance.
- Design patterns: shared step with the words given from outside.
- Things to be careful about: the listed emails become sources of the question, so that "the first one" can be understood.

## 7. My Understanding

The colleague who fetches the right letter from the pile, and asks when two look alike.
