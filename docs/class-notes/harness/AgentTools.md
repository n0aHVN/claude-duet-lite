# AgentTools

[Back to the index](../README.md)

[AgentTools.java](../../../backend/src/main/java/com/claudeduet/harness/AgentTools.java) · component (package `harness`)

## 1. Purpose

- Exists to: give the model the list of tools in the form that strict mode needs.
- Solves: our tools have optional arguments, but strict mode wants every argument filled in.

## 2. Responsibilities

1. Ask the MCP server for its tools and keep those of `ToolPolicy`.
2. Turn an optional argument into a required one that may be null. Only `from` must have a value.
3. Read the arguments that the model wrote, without the nulls.

## 3. Key Methods

| Method | What it does |
|---|---|
| `list()` | The tools as the model sees them; for a worker only its own |
| `arguments()` | The arguments of one call as a map; refuses anything that is not a JSON object |

### Example

The argument `sender` of `gmail_search_messages`:

```text
MCP server : "sender": { "type": "string", "maxLength": 254, … }               optional
Model sees : "sender": { "type": ["string", "null"], "description": "…" }      required
```

The model answers, and `arguments()` removes what is null, empty or the word "null":

```text
{ "keywords": null, "sender": "Shop", "to": "", "from": "2025-12-27T00:00:00+07:00", … }
  → { sender=Shop, from=2025-12-27T00:00:00+07:00 }
```

## 4. Dependencies

- Uses: `McpToolClient`, `ToolPolicy`.
- Called by: `AgentLoop`, `Worker`.
- Collaborates with: `ToolDefinitions.check`, which still checks every value.

## 5. Position in Workflow

- Called when: an agent starts, and for each tool that the model asks for.
- Gets data from: the MCP server and the model.
- Gives data to: the model and `ToolExecutor`.

## 6. Important Notes

- Business rules: the model must choose `from`, because without it a search silently covers only 7 days. The agent is told to look back one year, a worker to stay inside its period. Limits such as `maxLength` are left out here, because not every provider accepts them. The tool checks them later.
- Design patterns: adapter.
- Things to be careful about: the model passes a label such as `S1` as `message_id`, never an ID of Google.

## 7. My Understanding

It is the translator between the menu of the kitchen and the menu that the guest can read.
