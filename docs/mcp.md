# MCP in this project

The Model Context Protocol (MCP) is a standard way to connect an AI application to tools and data. It says how to find and call a tool. It does not say who may call it: that stays our job.

## Roles

| Role | Meaning | Here |
|---|---|---|
| Host | The application that uses the model and decides what may happen | The backend, above all `ToolExecutor` |
| Client | The host's connection to one server | `McpToolClient` |
| Server | Offers the capabilities | `McpServerConfig`, at `/mcp` |

Host, client and server are one program here. The reason is in [ADR 0007](adr/0007-mcp-inside-the-backend.md).

## Transports

| Transport | How it works | Good for |
|---|---|---|
| stdio | The host starts the server as a child process and they talk over standard input and output | Local tools, one client |
| Streamable HTTP | The client sends each message with HTTP POST; the server answers with JSON or a stream | Several clients or a remote server; needs authentication |

We use Streamable HTTP on `127.0.0.1` with a secret that changes at every start. All messages are JSON-RPC 2.0.

## Primitives

| Primitive | Who decides to use it | Here |
|---|---|---|
| Tools: actions | The model proposes a call | `gmail_search_messages`, `gmail_get_message`, `calendar_list_events`. The seven tools of the approval step, `gmail_send_reply`, `gmail_send_new`, `gmail_find_sent`, `calendar_create_event`, `calendar_move_event`, `calendar_find_event` and `calendar_search_events`, are never offered to a model |
| Resources: data to read | The application | Not used |
| Prompts: templates | The user | Not used; our prompts are files in the backend |

A client can also offer features to a server, such as sampling (the server asks for a model answer) and elicitation (the server asks the user). We use none.

## One call, step by step

```mermaid
sequenceDiagram
  participant A as Workflow or agent
  participant E as ToolExecutor
  participant C as McpToolClient
  participant S as MCP server
  participant G as Google
  A->>E: run, tool, arguments
  E->>E: tool known? arguments valid? run open and access granted?
  E->>C: only if everything is allowed
  C->>S: tools/call with the secret
  S->>S: check the arguments again
  S->>G: read, at most 2 retries
  G-->>S: emails or events
  S-->>C: evidence, or an error with isError
  C-->>E: result
  E->>E: record the call without private values
  E-->>A: result
```

The first call is preceded by `initialize`, where both sides agree on the version and capabilities.

## Two kinds of failure

- **The tool ran into a problem**, such as a wrong argument or no access: a normal result with `isError: true` and a JSON text with `code`, `message`, `source` and `retryable`. The model can read it and correct itself.
- **The message itself is wrong**, such as an unknown tool: a JSON-RPC error. `ToolExecutor` refuses unknown tools earlier, with `INVALID_TOOL`.

## See it

- [Saved exchange](evidence/mcp-trace.json) with made-up data: `initialize`, `tools/list`, three good calls, one wrong argument, one unknown tool.
- To create it again, run from `backend/`: `.\mvnw.cmd test "-Dtest=McpProtocolTests"`. It is written to `backend/target/mcp-trace.json`.
- [Contract of the tools](../specs/001-connectors-mcp/contracts/mcp-tools.md)
