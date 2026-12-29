# Contract: MCP tools

Exactly three tools. All are read-only, permission `ALLOW`. Unknown arguments are rejected.

| Tool | Arguments |
|---|---|
| `gmail_search_messages` | `keywords` (1–200 characters), `sender` (1–254), `from`, `to`, `unread_only`, `max_results`; all optional |
| `gmail_get_message` | `message_id` (required) |
| `calendar_list_events` | `from`, `to`, `max_results`; all optional |

- `from` and `to` are ISO 8601 date-times with an offset; `from` must be before `to`.
- `max_results` is 1–20, default 10. Larger values are rejected as invalid.
- Default range: mail from the last 7 days; events for the next 7 days. If only one end is given, the
  other is set to make 7 days, except that mail with only `from` runs to now.

## Success

```json
{
  "status": "OK",
  "records": [
    {
      "source_id": "calendar:abc123",
      "source_type": "CALENDAR",
      "provider_id": "abc123",
      "retrieved_at": "2026-12-23T08:00:00Z",
      "excerpt": "Weekly sync",
      "metadata": {
        "title": "Project Alpha sync",
        "start": "2026-12-24T10:00:00+07:00",
        "end": "2026-12-24T10:30:00+07:00",
        "time_zone": "Asia/Ho_Chi_Minh",
        "all_day": false
      },
      "missing_fields": ["attendees"]
    }
  ],
  "more_available": false
}
```

- No matches: `"status": "EMPTY"` with no records.
- Gmail metadata: `sender`, `subject`, `date`, `unread`.
- Calendar metadata also has `attendees`, at most 20 people without rooms, and `attendee_count`. If Google left some
  attendees out, `attendee_count` is missing. `updated` is the time of the last change of any kind; it is left out when Google
  does not give it (CDL-22). `location` is left out when the event has none (CDL-23).
- The Calendar excerpt is the event's description. `end` is not part of the event: an event of the whole of 24/12 ends
  on `2026-12-25`. `time_zone` is that of the event, otherwise that of the calendar.
- Email and event text is untrusted data, and the tool descriptions say so.

## Errors

Returned with `isError: true` as `{"code", "message", "source", "retryable"}`:

| Code | When | Google contacted |
|---|---|---|
| `INVALID_TOOL` | Tool not registered | No |
| `INVALID_ARGUMENTS` | Message names the field and the fix | No, unless Google itself refuses the request |
| `PERMISSION_DENIED` | Not connected, disconnected during the read, scope missing or access expired; sign in again | Not retried |
| `NOT_FOUND` | No such message, or it is in Spam or Trash | Yes |
| `CONNECTOR_UNAVAILABLE` | Temporary failure after 2 retries or 30 s, counted for all requests of one call together, or a Calendar list that Google did not finish | Yes |

Messages never contain tokens or email content.

`INVALID_TOOL` comes from the tool executor. A client that sends an unknown name to `/mcp` itself gets a JSON-RPC error
(`-32602`), as MCP requires.
