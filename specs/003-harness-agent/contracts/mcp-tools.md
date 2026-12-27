# Contract: MCP tools, changes

Adds to the [contract of spec 001](../../001-connectors-mcp/contracts/mcp-tools.md). Still three tools, all read-only.

| Tool | Change | Ticket |
|---|---|---|
| `gmail_search_messages` | new optional argument `mailbox` | CDL-52 |
| `gmail_get_message` | `excerpt` holds up to 10,000 characters; new field `truncated` | CDL-15 |
| `calendar_list_events` | none | |

## `mailbox`

| Value | Searches |
|---|---|
| `received` (default) | received email, archived email included |
| `sent` | email that the user sent |
| `all` | both |

Drafts, spam and trash are never searched. Another value is `INVALID_ARGUMENTS`. An email to oneself counts as sent.

## `truncated`
`true` when the text was longer than what was returned. Search previews stay at 500 characters and have no such field, because
they are always only the beginning.
