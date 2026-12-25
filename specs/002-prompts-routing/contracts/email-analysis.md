# Contract: email analysis, v1

Exact structure: [schema.json](../../../backend/src/main/resources/prompts/email-analysis/v1/schema.json).

| Field | Rule |
|---|---|
| `evidence_quote` | Text that occurs in the subject or body; line breaks may differ |
| `status` | `ok` or `cannot_extract`; with `cannot_extract` every other value is `unknown` and `announced` is false |
| `priority` | `high`, `normal`, `low`; `unknown` only with `cannot_extract` |
| `reason`, `summary`, `action` | Main language of the email; not empty; `action` is `none` when nothing is needed |
| `meeting.announced` | False means every other meeting field is `unknown` |
| `meeting.date`, `start_time`, `end_time` | Real `YYYY-MM-DD` and `HH:MM`, or `unknown`; end after start |
| `meeting.time_zone` | IANA name; required when a time is given |

Input: sender, subject, body, time received with weekday, the user's time zone.
