# Contract: starting a run

`POST /api/runs` needs a signed-in session and the CSRF token, like every other change
([spec 001](../../001-connectors-mcp/contracts/rest-api.md)).

```json
{ "request": "Why was the Project Alpha meeting moved?", "previousRunId": null }
```

Response `200`, after the run has ended:

```json
{
  "id": "6f0c…",
  "status": "COMPLETED",
  "stopReason": "CLARIFICATION_ASKED",
  "reply": "Which Project Alpha meeting do you mean: Monday or Thursday?",
  "route": {
    "recommendedPattern": "SINGLE_AGENT",
    "selectedPattern": "CLARIFY",
    "confidence": 0.52,
    "reason": "Confidence 0.52 is below 0.7"
  }
}
```

| Case | Result |
|---|---|
| Question, refusal | `200`, `COMPLETED`, stop reason `CLARIFICATION_ASKED` or `DECLINED` |
| Selected pattern not built yet | `200`, `FAILED`, `PATTERN_NOT_AVAILABLE` |
| Model unavailable, refused, cut off or not configured | `200`, `FAILED`, `MODEL_FAILED`; the reply names the cause |
| Empty request, or over 2000 characters | `400`; no run, no model call |
| `previousRunId` unknown, of another user, or not a question | `400`; no run |
| Not signed in | `401` |
