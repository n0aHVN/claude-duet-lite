# Contract: request analysis, v1

The model describes the request. It does not plan or decide.

```json
{
  "intent": "MEETING_INVESTIGATION",
  "required_capabilities": ["gmail", "calendar"],
  "subtasks": [
    { "name": "find the event", "capability": "calendar", "independent": false },
    { "name": "read related emails", "capability": "gmail", "independent": false }
  ],
  "known_workflow": "none",
  "requires_dynamic_execution": true,
  "separate_requests": 1,
  "question": "none",
  "recommended_pattern": "SINGLE_AGENT",
  "confidence": 0.91
}
```

| Field | Rule |
|---|---|
| `intent` | `DAILY_BRIEF`, `MEETING_INVESTIGATION`, `MULTI_SOURCE_REVIEW`, `LOOKUP`, `NOT_SUPPORTED`, `UNCLEAR` |
| `required_capabilities`, `subtasks[].capability` | Registered: `gmail`, `calendar`; each subtask uses one listed capability |
| `subtasks` | 0 to 5; `independent` means it needs no result of another subtask |
| `known_workflow` | A registered name or `none` |
| `separate_requests` | 1 or more; more than 1 means the user is asked |
| `question` | One question for the user, or `none`; required when `intent` is `UNCLEAR` |
| `recommended_pattern` | `WORKFLOW`, `SINGLE_AGENT`, `MULTI_AGENT`, `DIRECT_TOOL`, `CLARIFY`, `DENY` |
| `confidence` | 0 to 1 |

`NOT_SUPPORTED` covers what the product never does: sending or deleting email, changing or deleting
events, inviting people. Later tickets add capabilities: drafts (CDL-24), events (CDL-29), project
documents (CDL-30).
