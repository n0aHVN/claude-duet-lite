# Data Model: Prompts and Routing

Migration `V3__routing.sql`. Existing tables: [spec 001](../001-connectors-mcp/data-model.md).

## Changed: `run`

| Field | Rule |
|---|---|
| `previous_run_id` | New. Empty, or a run of the same user that ended with `CLARIFICATION_ASKED`; set to empty when that run is deleted |
| `reply` | New. Text shown to the user; empty until the run ends |
| `request` | Unchanged; 1 to 2000 characters, checked before any model call |
| `stop_reason` | Existing. This feature uses `CLARIFICATION_ASKED`, `DECLINED`, `PATTERN_NOT_AVAILABLE`, `MODEL_FAILED` |
| `tokens`, `cost` | Existing. Totals of the run's model calls; cost stays empty if any call reports none |
| `prompt_version`, `model_id` | Removed (R5); never filled so far |

## New: `route_decision`

| Field | Rule |
|---|---|
| `run_id` | Primary key; deleted with the run |
| `recommended_pattern` | Empty when no valid description exists |
| `selected_pattern` | Required: `WORKFLOW`, `SINGLE_AGENT`, `MULTI_AGENT`, `DIRECT_TOOL`, `CLARIFY`, `DENY` |
| `workflow` | Registered name; required for `WORKFLOW`, otherwise empty |
| `confidence` | 0 to 1; empty when no valid description exists |
| `reason` | Required; written by code, never by the model |

## Existing: `span`, type `MODEL_CALL`

`name` is the prompt name. `outcome` is `VALID`, `INVALID` or `FAILED`; `error_code` holds the failure
reason. `sanitized_args` holds `prompt_version`, `prompt_sha256`, `model`, `input_tokens`,
`output_tokens`, `cost_usd`. It never holds prompt, request or email text.

## In memory only

- **Email record**: [contracts/email-analysis.md](contracts/email-analysis.md)
- **Request description**: [contracts/request-analysis.md](contracts/request-analysis.md)
- **Registered workflow**: name, description, needed capabilities. First entry: `daily-brief`.
- **Worker availability and budget**: input of the policy engine; no workers until CDL-21 and CDL-22.
