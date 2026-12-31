# ToolPolicy

[Back to the index](../README.md)

[ToolPolicy.java](../../../backend/src/main/java/com/claudeduet/mcp/ToolPolicy.java) · component (package `mcp`)

## 1. Purpose

- Exists to: hold the fixed list that decides before every action: allowed, needs approval, or forbidden.
- Solves: neither a model nor an email can add an action, because the list is code.

## 2. Responsibilities

1. Name each tool with the reason why it is needed.
2. State its permission and its risk.
3. Say which tools a worker of a review may use.

## 3. Key Methods

| Method | What it does |
|---|---|
| `find()` | The rule of a tool, also for one caller; empty means forbidden |
| `allowed()` | Names of the tools that run without approval, also for one caller |
| `Caller` | Who asks: `APP` (reads only), `EMAIL_WORKER`, `CALENDAR_WORKER`, `WATCH` (the email watch: search and open emails only) or `APPROVAL` (everything about a card, after a button was pressed), each with its tools |
| `Rule` | Tool, permission (`ALLOW`, `ASK`), reason and risk |

### Example

```text
find("gmail_get_message") → Rule[gmail_get_message, ALLOW, "read the text that a preview cuts off", HIGH]
find("gmail_send")        → empty: forbidden, and the model never sees such a tool
find(EMAIL_WORKER, "calendar_list_events") → empty: this tool belongs to the other worker
```

## 4. Dependencies

- Uses: nothing.
- Called by: `ToolExecutor`, `AgentTools`, `Worker`, `EmailWatch` (names its caller).
- Collaborates with: `ToolDefinitions`, which describes the same tools.

## 5. Position in Workflow

- Called when: the list of tools for the model is made, and before every call.
- Gets data from: code only.
- Gives data to: `AgentTools` and `ToolExecutor`.

## 6. Important Notes

- Business rules: a tool that is not on the list is forbidden. `gmail_send_reply`, `gmail_send_new`, `calendar_create_event` and `calendar_move_event` have `ASK` and belong only to `APPROVAL`, so no model can call them.
- Design patterns: allow list.
- Things to be careful about: the list is code on purpose. Data that someone can change must not decide what is allowed.

## 7. My Understanding

It is the guest list at the door: not on it means not in.
