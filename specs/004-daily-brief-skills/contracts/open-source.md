# Contract: sources of an answer

## In the answer of `POST /api/runs` and in a conversation

`sources`: list of `position` (from 1), `type` (`GMAIL` or `CALENDAR`) and `line`, the text that the page shows. `reply` no longer
repeats this list. A brief names its sources as `[1]` in the text.

## `GET /api/runs/{id}/evidence/{position}`

| Field | Content |
|---|---|
| `type`, `sender`, `subject`, `sentAt`, `title`, `startsAt`, `endsAt`, `allDay`, `retrievedAt` | the saved details; what does not belong to the type is null |
| `text` | list of plain texts: the supporting passages, or the preview when the answer used only that; empty for an event |
| `textState` | `SHOWN`, `GONE` (deleted or in the trash), `UNAVAILABLE` (cannot be read now), `NONE` (event) |
| `gmailUrl` | link to the email in Gmail; null for an event and when it is gone |

| Case | Response |
|---|---|
| Not signed in | 401 |
| Unknown run, run of another user, unknown position | 404 with code `SOURCE_NOT_FOUND`, always the same |

The page shows `text` as plain text only.

## Prompt `agent-answer` v2

As v1, with `quotes` as the first field: list of `source_label` and `quote`, words copied from an opened email. Every opened email in
`source_labels` needs at least one quote that occurs in its text; white space does not matter.
