# ToolResult

[Back to the index](../README.md)

[ToolResult.java](../../../backend/src/main/java/com/claudeduet/mcp/ToolResult.java) · `record` (package `mcp`)

## 1. Purpose

- Exists to: carry the answer of one tool call, good or bad, in one form.
- Solves: the same JSON is needed by the server, the client, the executor and later the model.

## 2. Responsibilities

1. Turn a `ReadResult` into JSON.
2. Turn a `ConnectorException` into the error JSON of the contract.
3. Convert to and from the MCP message.

## 3. Key Methods

| Method | What it does |
|---|---|
| `of()` | A successful answer |
| `change()` | A change that succeeded, with the ID of what was made |
| `done()` | `OK` when something was created or found, `EMPTY` when nothing was found |
| `failure()` | An error with `code`, `message`, `source`, `retryable` |
| `refusal()` | An error for a call that code did not run |
| `toMcp() / fromMcp()` | Convert to and from `CallToolResult` |
| `errorCode()` | The code of an error, null when the call succeeded |

### Example

```json
{
  "code": "PERMISSION_DENIED",
  "message": "Gmail may not be read. Sign in with Google again and allow the access",
  "source": "GMAIL",
  "retryable": false
}
```

This is the content of an error. In a log line it is only `ToolResult[PERMISSION_DENIED]`; a success is `ToolResult[OK]`.

## 4. Dependencies

- Uses: Jackson, `CallToolResult` of the MCP SDK.
- Called by: `McpServerConfig`, `McpToolClient`, `ToolExecutor`.
- Collaborates with: `ReadResult`, `ConnectorException`.

## 5. Position in Workflow

- Called when: at the end of every tool call.
- Gets data from: a connector result or an exception.
- Gives data to: the caller of `ToolExecutor`, such as `DirectLookup` or `AgentLoop`.

## 6. Important Notes

- Business rules: `EMPTY` is a success, not an error. An error is returned to the model, so it can correct itself.
- Design patterns: immutable DTO with static factories.
- Things to be careful about: it is sent as text, not as MCP structured content, because the SDK writes unexpected structured content to the log. `toString()` hides the content.

## 7. My Understanding

This is the envelope around every tool answer. One flag says whether it holds evidence or an error, and the inside is JSON that a model can read.
