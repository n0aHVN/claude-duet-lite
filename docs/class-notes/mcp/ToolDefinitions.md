# ToolDefinitions

[Back to the index](../README.md)

[ToolDefinitions.java](../../../backend/src/main/java/com/claudeduet/mcp/ToolDefinitions.java) · `@Component` (package `mcp`)

## 1. Purpose

- Exists to: be the one list of tools that exist, with everything that is known about each.
- Solves: without one list, the server, the checks and the audit could each have a different idea of a tool.

## 2. Responsibilities

1. Name and describe the tools, with a typed schema for their arguments: three read for a model, `gmail_send_reply` and `gmail_send_new` send an approved email and `gmail_find_sent` looks for it, `calendar_create_event` creates an approved event `calendar_move_event` moves one, and `calendar_find_event` and `calendar_search_events` look for one.
2. Check arguments before anything leaves the app.
3. Say which Google permission a tool needs and which arguments are private.

## 3. Key Methods

| Method | What it does |
|---|---|
| `all()` | Every tool, for the server to register |
| `find()` | One tool by name; empty when it is not registered |
| `Definition.check()` | Throws `INVALID_ARGUMENTS` with the field and the fix |

### Example

`check()` for `gmail_search_messages`:

| Arguments | Result |
|---|---|
| `{ "sender": "lan@example.com", "max_results": 3 }` | accepted |
| `{ "max_results": 50 }` | `max_results is wrong: must have a maximum value of 20. How many results at most, 1 to 20.` |
| `{ "folder": "x" }` | `There is an unknown argument. Allowed: keywords, sender, mailbox, from, to, unread_only, max_results` |
| `{ "from": "today" }` | `from is not a time. Earliest time, ISO 8601 with an offset, such as …` |

`find("gmail_send")` is empty, because no such tool exists.

## 4. Dependencies

- Uses: the JSON schema validator, `ConnectorException`, `SourceType`.
- Called by: `McpServerConfig`, `ToolExecutor`. The agent gets the descriptions through the MCP server, in `AgentTools`.
- Collaborates with: `GmailQuery` and `CalendarRange`, which check what a schema cannot say, such as the order of dates.

## 5. Position in Workflow

- Called when: at start-up to register the tools, then before every call.
- Gets data from: schemas written in the class itself.
- Gives data to: the MCP server (tool list) and the executor (checks).

## 6. Important Notes

- Business rules: nothing deletes; only the approval step may use the last seven tools; creating and moving an event have no field for guests; an unknown argument is refused; `max_results` is 1 to 20; dates need an offset.
- Design patterns: registry.
- Things to be careful about: the description is what a model reads to choose a tool, so it is part of the behaviour. Each one says that email and event text is data, not instructions. An error message must not repeat the value it refuses.

## 7. My Understanding

This is the menu of the kitchen door: what can be ordered and how to fill in the order. If it is not on the menu, it does not exist.
