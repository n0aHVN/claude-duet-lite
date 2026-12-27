# AppStoppingException

[Back to the index](../README.md)

[AppStoppingException.java](../../../backend/src/main/java/com/claudeduet/mcp/AppStoppingException.java) · unchecked exception

## 1. Purpose

- Exists to: say that a read failed because the app is being stopped.
- Solves: such a run was closed as "Gmail did not answer" and could not be continued.

## 2. Responsibilities

1. Leave the run open.
2. Answer 503, so that the page waits for the backend instead of showing an error.

## 3. Key Methods

| Method | What it does |
|---|---|
| `AppStoppingException()` | Has a fixed message without content |

### Example

```text
Ctrl+C while the model writes the search values
→ Spring lets the request finish, but the web server takes no new connections
→ McpToolClient cannot reach the MCP server of the same app
→ AppStoppingException → the run stays open → the chat shows the restart icon
```

## 4. Dependencies

- Uses: `@ResponseStatus`.
- Called by: `McpToolClient`.
- Collaborates with: `RunService`, which does not end the run.

## 5. Position in Workflow

- Called when: a tool cannot be reached and the app is being stopped.
- Gets data from: `ContextClosedEvent`, through `McpToolClient`.
- Gives data to: the frontend, as 503.

## 6. Important Notes

- Business rules: it is neither a failure of Google nor an end of the run.
- Design patterns: exception for a rare exit.
- Things to be careful about: code that catches every `RuntimeException` around a read must let this one through.

## 7. My Understanding

It is the shop assistant who says "we are closing, your order is kept" instead of "we do not have that".
