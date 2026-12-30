# McpServerConfig

[Back to the index](../README.md)

[McpServerConfig.java](../../../backend/src/main/java/com/claudeduet/mcp/McpServerConfig.java) · `@Configuration` (package `mcp`)

## 1. Purpose

- Exists to: run the MCP server inside the backend, at `/mcp`.
- Solves: tools can be called with the standard protocol without starting a second process.

## 2. Responsibilities

1. Create the HTTP transport and the server.
2. Register each tool with the connector method that does the work.
3. Turn every failure into an error of the contract.

## 3. Key Methods

| Method | What it does |
|---|---|
| `mcpServer()` | Registers the ten tools: three reads, two that send, two that create or move an event, and three that look for a sent email or an event |
| `mcpServlet()` | Makes the server answer at `/mcp` |
| `call()` | Checks the arguments, runs the connector and builds the answer |

### Example

From a tool name to the code that reads:

```text
gmail_search_messages → gmail.search(user, GmailQuery.of(…), maxResults)
gmail_get_message     → gmail.get(user, messageId)
calendar_list_events  → calendar.list(user, CalendarRange.of(…), maxResults)
gmail_send_new        → gmail.sendNew(user, …)
calendar_create_event → calendar.create(user, …)
calendar_move_event   → calendar.move(user, …)
```

The answer to a `tools/call` holds the result as text:

```json
{ "content": [ { "type": "text", "text": "{\"status\":\"EMPTY\",\"records\":[],\"more_available\":false}" } ], "isError": false }
```

## 4. Dependencies

- Uses: `ToolDefinitions`, `GmailConnector`, `CalendarConnector`, MCP Java SDK.
- Called by: `McpToolClient`, over HTTP.
- Collaborates with: `SecurityConfig`, which lets in only requests with the secret.

## 5. Position in Workflow

- Called when: a tool is listed or called.
- Gets data from: the MCP request: arguments, and the user ID in `_meta`.
- Gives data to: the MCP client, as `ToolResult`.

## 6. Important Notes

- Business rules: the user never comes from the arguments, because a model writes those. Unexpected errors become `CONNECTOR_UNAVAILABLE` without details.
- Design patterns: adapter between the protocol and the connectors.
- Things to be careful about: the SDK's own argument check is off: its message follows no contract and is written to the log. Our check runs here again, although the executor has already done it.

## 7. My Understanding

This is the kitchen behind the door. It speaks MCP to the outside and calls the normal connector methods inside.
