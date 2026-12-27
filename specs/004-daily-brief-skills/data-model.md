# Data Model: Daily Brief Skills

CDL-13 has no migration; the tables of the extension are at the end. Table `span`: [spec 001](../001-connectors-mcp/data-model.md).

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

---

# Extension (CDL-53, 16, 33, 18, 19)

## `email` (`V6__email.sql`, CDL-53), entity `KeptEmail`

| Column | Rule |
|---|---|
| `id` | UUID, primary key |
| `user_id` | required, refers to `app_user` |
| `gmail_message_id` | required; unique together with `user_id` |
| `gmail_thread_id` | required |
| `sender`, `subject` | empty when the email has none; at most 500 characters, as in `evidence` |
| `received_at` | required |
| `encrypted_preview` | required, may hold an empty text |
| `encrypted_text` | empty until the email is opened; at most 10,000 characters before encryption |
| `text_cut` | required; true when the email is longer |
| `priority` | `HIGH`, `NORMAL`, `LOW` or empty |
| `priority_reason` | at most 200 characters |
| `uncertain`, `suspicious` | true or false |
| `quote_start`, `quote_length` | where in the text the reason is; both or none |
| `rubric_version` | 12 characters |
| `first_read_at` | required |
| `expires_at` | always empty until CDL-54 |

`priority`, `priority_reason`, `uncertain`, `suspicious` and `rubric_version` are all set or all empty.

```text
not kept → preview kept → text kept → ranked
              └────────────┴───────────┴──→ deleted (gone in Gmail, spam, trash, Google disconnected)
```

## `evidence_passage` (`V7__evidence_passage.sql`, CDL-18)

| Column | Rule |
|---|---|
| `run_id`, `position` | refer to `evidence` |
| `start` | 0 or more, counted in the text as the tool returns it |
| `length` | more than 0 |

Primary key: all but `length`. An email without a row was used only by its preview.

## `span`, type `STAGE` (CDL-16)

| `name` | `outcome` | `sanitized_args` |
|---|---|---|
| `read`, `facts`, `rank`, `write`, `check` | `PASSED`, `SOURCE_MISSING`, `SKIPPED` or `FAILED` | counts only: `emails`, `events`, `more_emails`, `more_events`, `ranked`, `reused`, `missing` |

## In memory only

- **Brief facts**: meetings `M1`… with start, end, clash and over; emails `E1`… with text and ranking; missing sources.
- **Ranking**: label, quote, reason, uncertain, suspicious, priority.
- **Written brief**: language, sentence of the day, email lines, meeting notes, next actions; see [the contract](contracts/daily-brief.md).

## Files

- `evaluation/skill-triggers/two-skills/cases.json`: the labelled requests for both Skills. The old file and its report stay, because
  two of its requests had the label `none` only as long as the second Skill did not exist.
- `evaluation/email-priority/cases.json`: `sender`, `subject`, `text`, `expected`, `note`; 10 made-up emails, five of them the examples for
  CDL-34.
