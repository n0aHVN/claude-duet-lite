# SearchValues

[Back to the index](../README.md)

[SearchValues.java](../../../backend/src/main/java/com/claudeduet/harness/SearchValues.java) · final class (package `harness`)

## 1. Purpose

- Exists to: let the model turn a request into the values of one search, checked by code.
- Solves: both the direct lookup and the reply workflow need the same search.

## 2. Responsibilities

1. Ask the model for the values.
2. Check them with the rules of the tool, with one correction.
3. Fill in the missing period.

## 3. Key Methods

| Method | What it does |
|---|---|
| `context()` | The values of the prompt |
| `propose()` | The checked search, or null after two wrong answers |
| `Search.received()` | The same search, but only received email and at most so many results |

### Example

```text
"Reply to Lan about Alpha"
  model:  { "keywords": "Alpha", "sender": "Lan", "mailbox": "received", "from": "none", … }
  result: tool gmail_search_messages, period "from 2026-12-22 15:00 until now"
```

## 4. Dependencies

- Uses: `CheckedCall` with the prompt `lookup-arguments`, `GmailQuery`, `CalendarRange`, `ToolDefinitions`.
- Called by: `DirectLookup`, `ReplyWorkflow`.
- Collaborates with: `ToolExecutor`, which runs the search.

## 5. Position in Workflow

- Called when: a path needs exactly one search.
- Gets data from: the request and the earlier messages.
- Gives data to: the caller, which makes the tool call.

## 6. Important Notes

- Business rules: without a period: the last 7 days of email, the next 7 days of the calendar.
- Design patterns: shared component instead of inheritance.
- Things to be careful about: it only proposes: the caller calls the tool, and the tool is chosen by code.

## 7. My Understanding

It fills in the search form, and code checks the form before it is used.
