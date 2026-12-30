# ToolExecutor

[Back to the index](../README.md)

[ToolExecutor.java](../../../backend/src/main/java/com/claudeduet/mcp/ToolExecutor.java) · `@Component` (package `mcp`)

## 1. Purpose

- Exists to: be the only way to call a tool.
- Solves: if every call passes one place, no call can skip a check.

## 2. Responsibilities

1. Ask `ToolPolicy` first, then refuse unknown tools and wrong arguments.
2. Check that the run is still going and that its user allowed the access.
3. Call the tool through MCP.
4. Record the call, whatever happened.

## 3. Key Methods

| Method | What it does |
|---|---|
| `call()` | Validate, authorize, call, audit; returns a `ToolResult`. A worker is named as `Caller`; without one it is the app |
| `openSource()` | Reads one email again after its run has ended, because the user opens a source; the same checks and records |
| `callApproved()` | The only way to run a tool that needs approval, once for each run: the arguments must have the fingerprint that the user approved a moment ago |
| `findEvent(), searchEvents()` | Read one event, or those with a word, for the card and the check after it |
| `findSent()` | Looks whether an approved email was sent, after its run has ended |
| `refuse()` | Records a call that the agent refused itself, such as a third repetition; nothing is run |
| `authorize()` | Throws `PERMISSION_DENIED` when the call is not allowed |

### Example

```java
tools.call(runId, "gmail_search_messages", Map.of("max_results", 3))
```

| Case | Result | Span |
|---|---|---|
| All checks pass | `ToolResult[OK]` with the emails | `ALLOW`, `OK` |
| Gmail access was not granted | `PERMISSION_DENIED` | `DENY`, `ERROR` |
| The Email Worker asks for `calendar_list_events` | `PERMISSION_DENIED` | `DENY`, `ERROR` |
| Tool `gmail_send` | `INVALID_TOOL` | `DENY`, name `unknown_tool` |
| A tool with the permission `ASK` | `APPROVAL_REQUIRED`, nothing is run | `ASK`, `ERROR` |
| Google does not answer | `CONNECTOR_UNAVAILABLE` | `ALLOW`, `ERROR` |

## 4. Dependencies

- Uses: `ApprovalRepository`, `Fingerprint`, `RunStepRepository` (the key that stops a second sending), `ToolPolicy`, `ToolDefinitions`, `McpToolClient`, `AuditTrail`, `RunRepository`, `GoogleConnectionService`.
- Called by: `DirectLookup`, `AgentLoop`, `BriefWorkflow`, `Worker`, `ReplyWorkflow`, `EmailSender`, `EventCalendar`, `EventMaker`, `SourceController`.
- Collaborates with: `McpServerConfig`, behind the client.

## 5. Position in Workflow

- Called when: a workflow or the agent wants to read mail or calendar.
- Gets data from: the run ID, tool name and arguments, often written by a model.
- Gives data to: the caller, as `ToolResult`.

## 6. Important Notes

- Business rules: the user is taken from the run, never from the arguments, and the caller is set by code, never by a model. A refused call never reaches Google. A failure is returned, not thrown, so the model can react.
- Design patterns: facade, gatekeeper.
- Things to be careful about: after the check, a read goes through `SavedReads`, so a continued run sees the same items as before. Never retry here: `GoogleCalls` already did. In the audit, `DENY` means refused before the call; `ALLOW` with an error code means the call was made and failed.

## 7. My Understanding

This is the guard at the only door to Gmail and Calendar. The model may ask for anything, but this code decides, and it writes down every request.
