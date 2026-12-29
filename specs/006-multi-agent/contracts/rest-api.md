# Contract: REST

`POST /api/runs`, `POST /api/runs/{id}/resume` and the messages of `GET /api/conversations/…` get one more field, `workers`. It is an empty list
for every other path.

```json
"workers": [
  { "name": "EMAIL", "status": "COMPLETED", "reason": null, "read": 12, "findings": 4, "seconds": 9 },
  { "name": "CALENDAR", "status": "FAILED", "reason": "OUT_OF_TIME", "read": 0, "findings": 0, "seconds": 60 }
]
```
Email first. All numbers come from code; no text of an email or event. `findings` counts the accepted ones.

The page shows under the path: `Email helper: 12 emails read, 4 findings, 9 s` and `Calendar helper: failed, it took too long`.

New stop reasons: `WORKER_FAILED` ("One helper failed" for `PARTIAL`, "Both helpers failed" for `FAILED`), `WORKER_LIMIT` ("A helper did not
finish") and `NOT_COMPARED` ("Not compared").
