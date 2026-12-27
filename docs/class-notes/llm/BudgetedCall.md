# BudgetedCall

[Back to the index](../README.md)

[BudgetedCall.java](../../../backend/src/main/java/com/claudeduet/llm/BudgetedCall.java) · class (package `llm`)

## 1. Purpose

- Exists to: make the model calls of one prompt in one run.
- Solves: checked answers and the steps of an agent need the same limits, retries and records.

## 2. Responsibilities

1. Ask the budget before each call.
2. Take a saved answer instead of a call when the run continues.
3. Try again after a temporary failure.
4. Charge the call to the budget and report it to the listener.

## 3. Key Methods

| Method | What it does |
|---|---|
| `ask()` | One answer with its check; throws when a limit does not allow the call |
| `blocked()` | The limit that forbids this request now, or empty |
| `blockedWithAnswer()` | The same, but keeps room for the final answer |

### Example

A run may use 50,000 tokens and has used 30,000. The next request is estimated at 4,000 tokens and may answer with 1,500.

| Question | Needs | Result |
|---|---:|---|
| `blocked()` | 5,500 | empty, it may start |
| `blockedWithAnswer()` | 12,500 | empty |
| `blockedWithAnswer()` with a request of 8,000 | 20,500 | `TOKEN_LIMIT` |

## 4. Dependencies

- Uses: `ModelClient`, `RunBudget`, `ModelCallListener`.
- Called by: `CheckedCall`, `AgentLoop`.
- Collaborates with: `ModelException`, which names the limit.

## 5. Position in Workflow

- Called when: a prompt is used.
- Gets data from: a request with its messages.
- Gives data to: the caller, the budget and the trace.

## 6. Important Notes

- Business rules: only this class repeats a model call. An answer of an agent counts as a step; a call without an answer does not.
- Design patterns: wrapper around the client.
- Things to be careful about: a saved answer still counts for the limits. Tokens before a call are an estimate: the last counted size plus one token for every 3 new characters.

## 7. My Understanding

It is the cashier: nobody gets to the model without paying, and the receipt goes into the trace.
