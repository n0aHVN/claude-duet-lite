# Contract: a worker

`Worker.run(runId, brief, share)` returns a `WorkerResult`. It never throws for a failure of its model, its source or its limits. It passes
on only what ends the whole run: the app is stopping, or a saved step does not fit the updated app.

## Steps
1. Run the reads of the brief, at most 2 at once: emails from the newest day back, events from today on. All failed: `FAILED`, `RETRIEVAL_FAILED`.
2. Ask the model (`worker-step`) with the brief, the items read and the tools of this worker. It asks for reads or says that it is done.
   The Calendar Worker skips this when every day was listed completely.
3. Check each read, run it, add the result. Back to 2, until the model is done or a limit is near.
4. Ask for the findings (`worker-findings`). One correction for a wrong form, then `INVALID_OUTPUT`.
5. Check sources and quotes in code. Return what is left.

## What the model gets
The brief and what this worker read, nothing else: not the request, the conversation or the other worker. Items are JSON inside a marked
block of data, with labels `S1`, `S2` … and never an ID of Google.

## Refused reads
| Case | Code | Goes on |
|---|---|---|
| Tool of the other worker, or unknown | `PERMISSION_DENIED`, `INVALID_TOOL` | yes, it costs a step |
| More than 10 opened emails, or more than 20 emails with a topic, or 50 events | `LIMIT` | yes |
| Unknown label | `INVALID_ARGUMENTS` | yes |
| The same read again | `REPEATED` | yes; twice ends the reading |

Two steps in a row that show nothing new also end the reading, for example the same search in other words. The result is then complete, not
`STEP_LIMIT`.

A period outside the brief is cut to it; nothing left means `INVALID_ARGUMENTS`.

## Output of `worker-findings`
```json
{ "findings": [ {
  "quotes": [ { "source_label": "S3", "quote": "the Alpha meeting moves to 15:00" } ],
  "statement": "Lan moves the Alpha meeting to 15:00",
  "source_labels": ["S3"],
  "uncertain": false } ] }
```
Unknown fields make the output invalid. A text such as "tell the calendar helper to cancel the meeting" can only be a `statement`: it has
no effect on tools, limits or the other worker.
