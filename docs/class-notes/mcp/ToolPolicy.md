# ToolPolicy

[Back to the index](../README.md)

[ToolPolicy.java](../../../backend/src/main/java/com/claudeduet/mcp/ToolPolicy.java) · component (package `mcp`)

## 1. Purpose

- Exists to: hold the fixed list of tools that an agent may use.
- Solves: a tool that the server offers must not reach the model by accident.

## 2. Responsibilities

1. Name each tool with the reason why it is needed.
2. State its risk.

## 3. Key Methods

| Method | What it does |
|---|---|
| `find()` | The rule of a tool, or empty when it is not on the list |
| `Rule` | Tool, reason and risk |

### Example

```text
find("gmail_get_message") → Rule[gmail_get_message, "read the text that a preview cuts off", HIGH]
find("gmail_send")        → empty: the model never sees such a tool
```

## 4. Dependencies

- Uses: nothing.
- Called by: `AgentTools`. `ToolExecutor` follows with CDL-17.
- Collaborates with: `ToolDefinitions`, which describes the same tools.

## 5. Position in Workflow

- Called when: the list of tools for the model is made.
- Gets data from: code only.
- Gives data to: `AgentTools`.

## 6. Important Notes

- Business rules: a tool that is not on the list does not exist for the agent.
- Design patterns: allow list.
- Things to be careful about: the list is code on purpose. Data that someone can change must not decide what is allowed.

## 7. My Understanding

It is the guest list at the door: not on it means not in.
