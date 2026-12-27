# AgentLoop

[Back to the index](../README.md)

[AgentLoop.java](../../../backend/src/main/java/com/claudeduet/harness/AgentLoop.java) · component (package `harness`)

## 1. Purpose

- Exists to: answer a question that needs several reads.
- Solves: one search is not enough when the answer stands deep in an email, or when email and calendar are both needed.

## 2. Responsibilities

1. Ask the model for the next reads.
2. Check and run them, at most two at once, and give the results back.
3. Stop at a limit, at a repetition, or when the model needs no more reads.
4. Get the final answer and check its sources; `CompletionCheck` chooses the status.

## 3. Key Methods

| Method | What it does |
|---|---|
| `run()` | One question from the first read to the `Outcome` |

### Example

"What is my account name in the email from the shop?"

```text
step 1  model: gmail_search_messages { sender: "shop" }  → S1 "Your account", only the preview
step 2  model: gmail_get_message { message_id: "S1" }    → the whole text
step 3  model: needs no more reads
step 4  model: { "status": "answered", "answer": "It is lan_92.", "source_labels": ["S1"] }
code    S1 was read → COMPLETED, ANSWERED, with the source line
```

| When | Status and stop reason |
|---|---|
| 20 steps are used | `LIMIT_REACHED`, `STEP_LIMIT`, with the findings so far |
| the same read for the third time | `LIMIT_REACHED`, `NO_PROGRESS` |
| the model needs something from the user | `COMPLETED`, `HANDED_OVER`, with one question |
| Google did not answer any read | `FAILED`, `RETRIEVAL_FAILED` |
| the model asks for an action that needs approval | `WAITING_APPROVAL`, `APPROVAL_REQUIRED`; nothing was changed |

## 4. Dependencies

- Uses: `AgentTools`, `BudgetedCall`, `CheckedCall`, `ToolExecutor`, `ReadItems`, `RepeatCheck`, `CompletionCheck`.
- Called by: `RunService`, for the path `SINGLE_AGENT`.
- Collaborates with: `RunBudget`, which holds all limits.

## 5. Position in Workflow

- Called when: one read is not enough, or an email of the conversation has to be opened.
- Gets data from: `RunService`: request, conversation and the items that are meant.
- Gives data to: `RunService`: the `Outcome`.

## 6. Important Notes

- Business rules: the model proposes, code decides. The agent can only read.
- Design patterns: agent loop.
- Things to be careful about: a text that the model writes next to its reads is not an answer, and neither is an answer before the first read. A step starts only if there is still room for the final answer.

## 7. My Understanding

It is a researcher with a supervisor: the researcher says what to look up next, the supervisor fetches it, counts the hours and checks the footnotes.
