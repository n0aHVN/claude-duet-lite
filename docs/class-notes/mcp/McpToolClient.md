# McpToolClient

[Back to the index](../README.md)

[McpToolClient.java](../../../backend/src/main/java/com/claudeduet/mcp/McpToolClient.java) · `@Component` (package `mcp`)

## 1. Purpose

- Exists to: call the tools of our own MCP server.
- Solves: the rest of the app does not need to know anything about the protocol.

## 2. Responsibilities

1. Connect on first use, with the secret.
2. List and call tools for a given user.
3. Turn a broken connection or a timeout into `CONNECTOR_UNAVAILABLE`.

## 3. Key Methods

| Method | What it does |
|---|---|
| `tools()` | The tools that the server offers |
| `call()` | Calls one tool for one user |
| `close()` | Ends the connection when the app stops |

### Example

`call(userId, "gmail_search_messages", { "max_results": 3 })` sends this to `http://127.0.0.1:<port>/mcp`, with the header `Authorization: Bearer <secret>`:

```json
{
  "jsonrpc": "2.0",
  "id": "…",
  "method": "tools/call",
  "params": {
    "name": "gmail_search_messages",
    "arguments": { "max_results": 3 },
    "_meta": { "com.claudeduet/user-id": "00000000-0000-0000-0000-000000000001" }
  }
}
```

## 4. Dependencies

- Uses: `McpSecret`, MCP Java SDK, the port of the running server.
- Called by: `ToolExecutor`.
- Collaborates with: `McpServerConfig`, the other end of the connection.

## 5. Position in Workflow

- Called when: the executor has checked and allowed a call.
- Gets data from: `ToolExecutor`: user, tool name, arguments.
- Gives data to: `ToolExecutor`, as `ToolResult`.

## 6. Important Notes

- Business rules: it never tries again; only `GoogleCalls` retries.
- Design patterns: facade, lazy initialization.
- Things to be careful about: do not call it directly from new code: that would skip the authorization and the audit of `ToolExecutor`. Its time limit must stay longer than the 30 s of one read.

## 7. My Understanding

This is the waiter who carries an order to the kitchen and brings the plate back. Whether you may order is decided before.
