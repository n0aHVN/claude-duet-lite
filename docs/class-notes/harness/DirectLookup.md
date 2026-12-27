# DirectLookup

[Back to the index](../README.md)

[DirectLookup.java](../../../backend/src/main/java/com/claudeduet/harness/DirectLookup.java) · `@Component` (package `harness`)

## 1. Purpose

- Exists to: answer a question that needs one read of one source, such as "What is my latest email".
- Solves: the route `DIRECT_TOOL` was selected before, but nothing ran it. An agent loop would be too much for one read.

## 2. Responsibilities

1. Choose the tool from the source.
2. Ask the model for search values, and check them with the rules of the tool.
3. Make exactly one tool call.
4. Let `EntryAnswerer` ask the model for an answer and check its sources.
5. Return the reply with source lines and the named sources to save, or say plainly why there is no answer.

## 3. Key Methods

| Method | What it does |
|---|---|
| `run()` | All steps, in a fixed order; returns an `Outcome` |
| `search()` | Turns the values of the model into arguments and a period; refuses wrong ones |

### Example

"Show me my 3 latest emails", step by step:

```text
1. The model fills in the prompt lookup-arguments:
   { "keywords": "none", "sender": "none", "mailbox": "received", "from": "none", "to": "none", "unread_only": false, "max_results": 3 }
2. Code chooses the tool from the source:   GMAIL → gmail_search_messages
3. Code sets the missing period:            { "mailbox": "received", "from": "2026-12-18T08:30:00+07:00", "max_results": 3 }
4. One tool call reads three emails
5. The model fills in the prompt lookup-answer:
   { "status": "answered", "answer": "…", "source_ids": ["gmail:18f2a", "gmail:18f29", "gmail:18f25"] }
6. Code checks the three IDs and adds the lines under "Sources:"
```

How it can end:

| Case | `Outcome` |
|---|---|
| Answer found | `COMPLETED` / `ANSWERED` |
| No email in the period | `COMPLETED` / `NOT_FOUND`: "I found no matching email from … until now." |
| Gmail does not answer | `FAILED` / `RETRIEVAL_FAILED` |
| Two answers with an unknown source ID | `FAILED` / `INSUFFICIENT_EVIDENCE` |

## 4. Dependencies

- Uses: `CheckedCall` with the prompt `lookup-arguments`, `EntryAnswerer`, `ToolExecutor`, `ToolDefinitions`, `GmailQuery`, `CalendarRange`, `FoundEntries`, `ModelCallRecorder`, `RunBudget`, `CompletionCheck`.
- Called by: `RunService`.
- Collaborates with: `PolicyEngine`, which selected this path before.

## 5. Position in Workflow

- Called when: the policy engine selected `DIRECT_TOOL`, while the run is still open.
- Gets data from: `RunService`: run, source, request, earlier messages, budget.
- Gives data to: `RunService`, which ends the run with the outcome.

## 6. Important Notes

- Business rules: one tool call at most. "Nothing found", "could not be read" and "no reliable answer" are different outcomes. Without a period: the last 7 days of email, the next 7 days of the calendar. Only received email is searched, unless the question asks for sent email.
- Design patterns: fixed pipeline; result object (`Outcome`).
- Things to be careful about: the model never chooses the tool, so an instruction inside an email cannot start another call. After the read there is no step that could call a tool. A failure of the model is thrown as `ModelException` and handled by `RunService`.

## 7. My Understanding

It is a clerk with one errand: work out what to look for, look once, answer from what was found and show the source. If one look is not enough, it says so instead of guessing.
