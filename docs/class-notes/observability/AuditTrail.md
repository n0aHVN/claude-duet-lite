# AuditTrail

[Back to the index](../README.md)

[AuditTrail.java](../../../backend/src/main/java/com/claudeduet/observability/AuditTrail.java) · `@Component` (package `observability`)

## 1. Purpose

- Exists to: record every tool call of a run, and why an agent ended.
- Solves: you can see later what the assistant tried and what was refused, without storing private text.

## 2. Responsibilities

1. Save one `TOOL` span per call, also for refused calls.
2. Replace private values by their length.
3. Save one `AGENT` span at the end of an agent, with the reason and what it used.
4. Save one `WORKER` span for each worker, with its task and result in numbers.
5. Save one `REVIEW` span for each disagreement that a report shows.

## 3. Key Methods

| Method | What it does |
|---|---|
| `record()` | Saves one call |
| `exit()` | Saves how an agent ended: reason, steps, tokens, cost |
| `plan()`, `compaction()`, `resumed()` | Save the states of a plan, the size before and after shortening, and that a run was continued |
| `worker()` | Saves how a worker ended: period, limits, items read, findings accepted and refused |
| `disagreement()` | Saves what a report showed as different: time, place or state, and two source numbers |
| `card()` | Saves each change of a card: action, state and decision, never recipient or text |
| `stage()` | Saves one stage of a workflow: result and counts, never content |
| `sanitize()` | Keeps dates, limits and flags; hides everything else |

### Example

What is kept of the arguments:

```text
Call:  { "sender": "lan@example.com", "max_results": 3, "note": "secret text" }
Saved: { "sender": { "length": 15 }, "max_results": 3, "unknown_arguments": 1 }
```

The sender is private, so only its length is saved. `note` is no argument of the tool, so not even its name is saved.

## 4. Dependencies

- Uses: `SpanRepository`.
- Called by: `ToolExecutor`, `AgentLoop`, `Worker`, `ReviewOrchestrator`, `ReplyWorkflow`, `ApprovalService`.
- Collaborates with: `ModelCallRecorder`, which does the same for model calls.

## 5. Position in Workflow

- Called when: a tool call has ended.
- Gets data from: `ToolExecutor`.
- Gives data to: the `span` table.

## 6. Important Notes

- Business rules: search words, senders and message IDs become their length. Unknown argument names are only counted, because a model could put text there.
- Design patterns: audit log.
- Things to be careful about: it keeps only values it knows to be harmless, so a new argument is hidden until someone allows it. If saving fails, the call fails: no unrecorded calls.

## 7. My Understanding

This is the visitor book at the door. It says who came, when and whether they got in, but not what they talked about.
