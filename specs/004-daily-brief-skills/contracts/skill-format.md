# Contract: Skill format

Folder `backend/src/main/resources/skills/<name>/`:

```text
SKILL.md
references/<file>.md      # optional
CHANGELOG.md              # changes by version (CDL-33); never given to a model
```

`SKILL.md` starts with a YAML header:

```yaml
---
name: morning-brief
description: Prepares ... Use when ... Do not use for ...
metadata:
  version: "1"
  owner: ...              # CDL-33
  scope: ...              # CDL-33: what it covers, in one line
  required-tools: gmail_search_messages gmail_get_message calendar_list_events
---
```

| Field | Rule |
|---|---|
| `name` | 1 to 64 characters: `a-z`, `0-9` and single hyphens inside; equals the folder name |
| `description` | 1 to 1024 characters; third person; what it does, when to use it, when not |
| `metadata.version` | Required |
| `metadata.owner`, `metadata.scope` | Required from CDL-33 on |
| `metadata.required-tools` | Known tool names, separated by spaces. It informs; it grants nothing |
| Text | Not empty; under 500 lines; every linked `references/` file exists |

## Choosing a Skill, answer of the model

```json
{ "skill": "morning-brief" }
```

`skill` is the name of a found Skill or `none`. Any other value is invalid.
