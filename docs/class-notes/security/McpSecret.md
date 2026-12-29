# McpSecret

[Back to the index](../README.md)

[McpSecret.java](../../../backend/src/main/java/com/claudeduet/security/McpSecret.java) · `@Component` (package `security`)

## 1. Purpose

- Exists to: prove that a request to `/mcp` comes from this backend itself.
- Solves: other programs on the same PC can reach the port, but must not be able to call the tools.

## 2. Responsibilities

1. Create a random secret at each start.
2. Give the header value to our own MCP client.
3. Check the header of an incoming request.

## 3. Key Methods

| Method | What it does |
|---|---|
| `header()` | The value that our client sends in `Authorization` |
| `matches()` | Whether a received header is the right one |

### Example

```text
header()                → "Bearer " và 64 chữ số hex, mới ở mỗi lần khởi động
matches(header())       → true
matches("Bearer wrong") → false
matches(null)           → false
toString()              → McpSecret[]
```

## 4. Dependencies

- Uses: `SecureRandom`, `MessageDigest`.
- Called by: `SecurityConfig` (check), `McpToolClient` (send).
- Collaborates with: `McpServerConfig`, which serves the path that this secret protects.

## 5. Position in Workflow

- Called when: at start-up to create the secret, then on every request to `/mcp`.
- Gets data from: the random number generator.
- Gives data to: the security filter and the MCP client.

## 6. Important Notes

- Business rules: the secret lives only in memory. It is never stored, logged or configured, and changes with every restart.
- Design patterns: shared secret (bearer token).
- Things to be careful about: compare with `MessageDigest.isEqual`, which takes the same time for every wrong value. `toString()` must not show the secret.

## 7. My Understanding

This is a password that the app makes up for itself each morning. Only code inside the app knows it, so only the app can use its own tool door.
