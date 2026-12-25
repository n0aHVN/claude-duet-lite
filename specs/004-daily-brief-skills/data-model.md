# Data Model: Daily Brief Skills

No migration. Table `span`: [spec 001](../001-connectors-mcp/data-model.md).

## `span`, type `SKILL`

| Step | `name` | `outcome` | `sanitized_args` |
|---|---|---|---|
| Found | `catalog` | `DISCOVERED` | `skills`: list of name and version |
| Selected | Skill name, or `none` | `SELECTED` | `selected_by`: `WORKFLOW` or `MODEL`; `workflow` if it named the Skill |
| Loaded | Skill name | `LOADED` | `version`, `lines`, `characters` |
| File read | Skill name | `RESOURCE_READ` | `file`, `lines`, `characters` |
| File refused | Skill name | `REFUSED`, `error_code` `UNKNOWN_FILE` | empty: the wanted name can be model text |

Rules: Found comes first. Loading needs a selected Skill; reading a file needs a loaded one. Choosing with the
model also creates the `MODEL_CALL` span of spec 002, with prompt name `skill-selection`.

## In memory only

- **Skill**: name, description, version, needed tools; see [skill format](contracts/skill-format.md).
- **Registered workflow** (spec 002) gains `skill`: a Skill name or empty. `daily-brief` names `morning-brief`.

## File: trigger case

`evaluation/skill-triggers/cases.json`: a list of `request`, `expected` (Skill name or `none`) and `note` (why the
case is there).
