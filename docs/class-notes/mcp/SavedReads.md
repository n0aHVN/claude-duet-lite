# SavedReads

[Back to the index](../README.md)

[SavedReads.java](../../../backend/src/main/java/com/claudeduet/mcp/SavedReads.java) · functional interface

## 1. Purpose

- Exists to: let a read of a continued run find the same items as before.
- Solves: `mcp` must not know the package `harness`, but every read goes through `ToolExecutor`.

## 2. Responsibilities

1. Say what `ToolExecutor` needs.

## 3. Key Methods

| Method | What it does |
|---|---|
| `read()` | Does the read and reduces the result to what was found before; `scope` names the worker that reads, or is empty |

### Example

```text
ToolExecutor: allowed? valid? → SavedReads.read(run, "email", "gmail_search_messages", values, () → Gmail)
```

## 4. Dependencies

- Uses: `ToolResult`.
- Called by: `ToolExecutor`.
- Collaborates with: `ActiveRuns`, which implements it.

## 5. Position in Workflow

- Called when: each read of a run.
- Gets data from: the connectors.
- Gives data to: `ToolExecutor`.

## 6. Important Notes

- Business rules: the permission is checked before, also when a run continues.
- Design patterns: dependency inversion.
- Things to be careful about: the read always happens again, because no content is saved.

## 7. My Understanding

It is a socket: `mcp` offers it, and `harness` plugs in.
