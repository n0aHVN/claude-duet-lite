# Worker

[Back to the index](../README.md)

[Worker.java](../../../backend/src/main/java/com/claudeduet/agent/Worker.java) · `@Component` (package `agent`)

## 1. Purpose

- Exists to: carry out one brief on its own: read, ask for more, write findings.
- Solves: a long read of emails must not fill the space of the main work, and text of strangers must stay apart.

## 2. Responsibilities

1. Run the first reads of the brief: emails from the newest day back, events from today on.
2. Let the model ask for more reads, inside its tools, its period and its limits. A calendar that was listed completely needs no more.
3. Ask for the findings and have them checked.
4. Record what it did, without content.

## 3. Key Methods

| Method | What it does |
|---|---|
| `run()` | Carries out the brief and always returns a `WorkerResult` |
| `firstReads()` | Two reads at once, until the list is long enough or time is short |
| `readMore()` | The loop: the model asks, code checks and reads. Two steps in a row without anything new end it |
| `check()` | Refuses a read that is not allowed, repeated or outside the limits |
| `late()` | The recorded result of a worker that nobody waits for any more |

### Example

```text
brief: emails about "Alpha", 22/12–29/12
code   gmail_search_messages "Alpha"          → S1, S2, S3
model  open S2 and S3                          → both texts
model  open S2 again                           → refused, REPEATED
model  DONE
model  findings: 3                             → 2 accepted, 1 refused
result COMPLETED, 2 findings, read 3, opened 2
```

```text
brief: events about "Alpha", 29/12–05/01
code   calendar_list_events for each of 8 dates → S1 … S4, no day has more
model  findings: 2, each with exactly 1 event   → C1, C2
```

## 4. Dependencies

- Uses: `AgentTools`, `ToolExecutor`, `ReadItems`, `FindingCheck`, `CheckedCall`, `RunBudget`, `AuditTrail`.
- Called by: `ReviewOrchestrator`, tests.
- Collaborates with: `WorkerBrief`, `WorkerResult`.

## 5. Position in Workflow

- Called when: a review has written its briefs.
- Gets data from: the brief, Gmail or Calendar, the model.
- Gives data to: the caller, as `WorkerResult`.

## 6. Important Notes

- Business rules: it never sees the request, the conversation or the other worker. A failure of its model, source or limits is a result. Only an app that is stopping, or a saved step that does not fit, ends the whole run.
- Design patterns: bounded loop, allow list.
- Things to be careful about: each step sends the task and all items again, so there is no history that could grow. A worker that is too late is ignored: whoever closes the share first records how it ended.

## 7. My Understanding

It is a small version of the agent that knows one source and one job, and hands in a short list instead of everything it read.
