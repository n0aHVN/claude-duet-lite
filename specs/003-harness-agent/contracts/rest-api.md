# Contract: REST

All paths need the session; state-changing ones need the CSRF token, as before.

## `POST /api/runs`
```json
{ "request": "Who sent it?", "conversationId": "…" }
```
`conversationId` empty or missing starts a new conversation. It replaces `previousRunId` of
[spec 002](../../002-prompts-routing/contracts/rest-api.md): code finds the message before it.

The answer keeps its fields and gets `conversationId`. New value of `route.selectedPattern`: `ANSWER_FROM_CONTEXT`.

| Error | When |
|---|---|
| 400 `INVALID_REQUEST` | as before |
| 400 `INVALID_CONVERSATION` | unknown, or of another user; nothing is saved |

## `GET /api/conversations/latest`
```json
{ "id": "…", "messages": [ { "runId": "…", "request": "…", "reply": "…", "status": "COMPLETED", "stopReason": "ANSWERED",
  "route": { "selectedPattern": "DIRECT_TOOL", "workflow": null, "reason": "…" }, "canContinue": false } ] }
```
The newest 50 messages, oldest first. 204 when there is no conversation. For a message without a reply, `reply` and `status`
are `null`. `canContinue` is always `false` before CDL-31. It is `true` only for the latest interrupted message.

## `POST /api/runs/{id}/resume` (CDL-31)
No body. The answer is the same as for `POST /api/runs`.

| Case | Answer |
|---|---|
| Interrupted, within 23 hours | 200, after the run has ended |
| Already ended, or expired | 200 with the earlier result; nothing runs |
| Being handled right now | 409 `RUN_ACTIVE` |
| Unknown, or of another user | 404 `RUN_NOT_FOUND` |
| The app is being stopped, also for `POST /api/runs` | 503; the run stays open and can be continued |

## `stopReason`, new values

| `status` | `stopReason` | Meaning |
|---|---|---|
| `COMPLETED` | `HANDED_OVER` | The agent asks the user one question; the next message can answer it |
| `PARTIAL` | `SOURCE_MISSING` | Answered, but a source could not be read; the reply names it |
| `PARTIAL` | `SOURCE_CUT` | Not found in the part of the email that was read |
| `LIMIT_REACHED` | `STEP_LIMIT`, `TOKEN_LIMIT`, `COST_LIMIT`, `NO_PROGRESS` | Next to `OUT_OF_TIME`; the reply names the reason and what was found |
| `WAITING_APPROVAL` | `APPROVAL_REQUIRED` | An action needs approval |
| `FAILED` | `NO_DECISION` | The model twice gave neither a read nor an answer |
| `FAILED` | `INTERRUPTED` | Not continued in time, or Google was disconnected |
| `FAILED` | `CANNOT_CONTINUE` | A saved step does not fit the updated app |
