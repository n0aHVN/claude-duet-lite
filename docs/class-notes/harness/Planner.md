# Planner

[Back to the index](../README.md)

[Planner.java](../../../backend/src/main/java/com/claudeduet/harness/Planner.java) · `@Component`

## 1. Purpose

- Exists to: plan the reads of the agent and check the plan in code.
- Solves: a model that reads without a plan forgets a part of the question, and a model that judges its own progress is too optimistic.

## 2. Responsibilities

1. Let the model propose one to five typed steps.
2. Decide in code when a step is done or has failed.
3. Ask for a new plan after a failed step, at most twice.

## 3. Key Methods

| Method | What it does |
|---|---|
| `first()` | The plan before the first read; code's own one-step plan when the model gives none |
| `again()` | A new plan after a failed step |
| `Plan.after()` | Takes over how the reads of one step ended |
| `Plan.describe()` | The plan as text for the prompt |

### Example

```text
"Why was my Alpha meeting moved?"

1. LIST_EVENTS,  done when ITEM_FOUND:   DONE      one event was found
2. SEARCH_EMAIL, done when ITEM_FOUND:   FAILED    no email matched
→ new plan
3. SEARCH_EMAIL, done when ITEM_FOUND:   DONE
4. OPEN_EMAIL,   done when EMAIL_OPENED: OPEN
```

## 4. Dependencies

- Uses: `CheckedCall`, the prompt `agent-plan`.
- Called by: `AgentLoop`.
- Collaborates with: `ProgressFile`, which keeps the states.

## 5. Position in Workflow

- Called when: the agent starts, and after a step failed.
- Gets data from: the question and the items that it is about.
- Gives data to: the prompt `agent-step` and the trace.

## 6. Important Notes

- Business rules: a plan cannot hold an action that changes something, because `Action` has only the three reads. The plan helps the agent but does not bind it.
- Design patterns: plan and execute, replanning.
- Things to be careful about: each agent run has one more model call, about half a second to a second.

## 7. My Understanding

The model writes the to-do list, but only code may tick a box.
