# AgentLoop

[Back to the index](../README.md)

[AgentLoop.java](../../../backend/src/main/java/com/claudeduet/harness/AgentLoop.java) · component (package `harness`)

## 1. Purpose

- Exists to: answer a question that needs several reads.
- Solves: one search is not enough when the answer stands deep in an email, or when email and calendar are both needed.

## 2. Responsibilities

1. Load the Skill that fits the question, if there is one, and put it into the prompt.
2. Let `Planner` plan the reads, and let `History` shorten the messages when they fill their space.
3. Ask the model for the next reads.
4. Check and run them, at most two at once, and give the results back.
5. Stop at a limit, at a repetition, or when the model needs no more reads.
6. Get the final answer and check its sources; `CompletionCheck` chooses the status.

## 3. Key Methods

| Method | What it does |
|---|---|
| `run()` | One question from the first read to the `Outcome` |

### Example

"What is my account name in the email from the shop?"

```text
plan    1. SEARCH_EMAIL, done when ITEM_FOUND  2. OPEN_EMAIL, done when EMAIL_OPENED
step 1  model: gmail_search_messages { sender: "shop" }  → S1 "Your account", only the preview
step 2  model: gmail_get_message { message_id: "S1" }    → the whole text
step 3  model: needs no more reads
step 4  model: { "quotes": [ { "source_label": "S1", "quote": "Your account name is lan_92" } ],
                 "status": "answered", "answer": "It is lan_92.", "source_labels": ["S1"] }
code    the words are in the text of S1 → COMPLETED, ANSWERED; it saves only their place
```

| When | Status and stop reason |
|---|---|
| 20 steps are used | `LIMIT_REACHED`, `STEP_LIMIT`, with the findings so far |
| the same read for the third time | `LIMIT_REACHED`, `NO_PROGRESS` |
| twice no real quote of an opened email | `FAILED`, `INSUFFICIENT_EVIDENCE` |
| the model needs something from the user | `COMPLETED`, `HANDED_OVER`, with one question |
| Google did not answer any read | `FAILED`, `RETRIEVAL_FAILED` |
| the model asks for an action that needs approval | `WAITING_APPROVAL`, `APPROVAL_REQUIRED`; nothing was changed |

## 4. Dependencies

- Uses: `SkillService`, `AgentTools`, `BudgetedCall`, `CheckedCall`, `ToolExecutor`, `ReadItems`, `RepeatCheck`, `CompletionCheck`.
- Called by: `RunService`, for the path `SINGLE_AGENT`.
- Collaborates with: `RunBudget`, which holds all limits.

## 5. Position in Workflow

- Called when: one read is not enough, or an email of the conversation has to be opened.
- Gets data from: `RunService`: request, conversation and the items that are meant.
- Gives data to: `RunService`: the `Outcome`.

## 6. Important Notes

- Business rules: the model proposes, code decides. The agent can only read.
- Design patterns: agent loop.
- Things to be careful about: a Gmail search without `from` gets one year back from code, because the tool alone covers only 7 days. The plan and the summary are model calls too and count for the limits. A text that the model writes next to its reads is not an answer, and neither is an answer before the first read. A step starts only if there is still room for the final answer.

## 7. My Understanding

It is a researcher with a supervisor: the researcher says what to look up next, the supervisor fetches it, counts the hours and checks the footnotes.
