# 0007. MCP server inside the backend

Status: Accepted (2026-12-25)

## Context
Every read of Gmail and Calendar must go through registered MCP tools. An MCP server is often a second program that talks over standard input and output (stdio). Here, that program would also need the database and the key that decrypts the Google token.

## Decision
- The server runs inside the backend at `/mcp`, over Streamable HTTP, on `127.0.0.1` only. It uses the MCP Java SDK 2.2.1 and its stateless server: each call stands alone, so there are no MCP sessions to manage.
- The only caller is the backend's own client. It proves itself with a random secret that is made at each start and kept in memory. A signed-in browser is refused.
- The user ID travels in `_meta`, never in the arguments, because a model writes the arguments.
- All code calls tools through `ToolExecutor`, which validates, authorizes, calls and records.

## Consequences
- One process, one place for secrets, and still the real protocol. A call costs one local HTTP request more than a direct method call.
- Other MCP clients cannot connect. That would need real authorization, such as OAuth.
- The SDK's own argument check is off. Its messages do not follow our error contract and are written to the log. Our check runs in the executor and again in the server.
- Results are sent as text, not as structured content, because the SDK writes unexpected structured content to the log. For the same reason its log level is fixed at `INFO`.
- The SDK works with Spring Boot 4.2.1 without a workaround.
- Not chosen: stdio (above), and direct Java calls, which would give no MCP evidence for the evaluation gateway.
