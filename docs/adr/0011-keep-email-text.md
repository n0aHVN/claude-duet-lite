# 0011. Email that the app has read is kept in the database

Status: Accepted (2026-12-27), built in CDL-53. Changes [ADR 0010](0010-conversation-first.md), which kept no email text.

## Context
The app reads the text of an email again from Gmail for each use. The daily brief, the question "Which emails are urgent?", opening a source and the email watch (CDL-47) all need the same emails. A search for 20 emails takes 21 requests, and without a saved priority the same email would be ranked by the model several times, perhaps with different results.

## Decision
A table `email` keeps each email that the app has read. It sits behind `GmailConnector`:

```text
agent, workflow, lookup → MCP tool → permission check → GmailConnector ─┬─► table email: use the kept text
                                                                        └─► Gmail: read what is missing, then keep it
```

- The tools, the permission check, the agent loop and the fixed workflows stay as they are. None of them knows where a text came from.
- Gmail is still asked which emails match a search, so a new email is never missed. Only the details of unknown emails are loaded. One more list request says which of the known ones are unread now.
- Before a kept text is used, Gmail is asked whether the email still exists. If it is gone or in the trash, the row is deleted.
- Preview and text are encrypted with the key that protects the Google token. At most 10,000 characters are kept.
- Priority, reason and "uncertain" are kept with the email and used again as long as the rubric is the same.
- An answer saves only where in an email its supporting passages are. The page cuts them out when a source is opened.
- Disconnecting Google deletes all rows.
- `expires_at` exists but stays empty. Deleting by age, and a service that hears from Google when an email is deleted, are an idea (CDL-54).

Calendar events are not kept, because they change and one request reads a whole day.

## Room for sending email later
Sending was an idea when this was written; [ADR 0013](0013-send-a-reply-after-approval.md) decides it. It gets no table here. The [data model](../04-data-model.md) shows its tables, so that `email` does not have to change: `email` holds what is in the mailbox, `outgoing_email` what the user wants to send. The Gmail ID joins them after sending. The thread ID is kept from the start, because a reply needs it.

## Considered and not adopted
| Idea | Why not |
|---|---|
| Keep no text, read it each time (ADR 0010) | Most private, but more requests, and nowhere to keep a priority |
| Keep only the quoted passage | Simple, but does not help the brief or the email watch |
| Let the model find the passage when a source is opened | It could find another passage than the one the answer used, so it proves nothing |
| Copy the whole mailbox | The app needs only what it reads |
| A table for calendar events | Events are moved and cancelled, so a copy could show a wrong time. One request reads a whole day, and Google keeps past events. What an answer used is already in `evidence` (ID, title, start, end, time of reading). An event that the app creates (CDL-29) is recorded with its approval and step |

## Consequences
- Private email text now lies on the user's computer. Whoever has both the database and the key can read it.
- Rows are not deleted by age, so the table grows, and an email that was deleted in Gmail stays until the app tries to use it. This is accepted for a local demo with one user. CDL-54 is needed before anybody else uses the app.
- A saved priority can be wrong for longer. A new version of the rubric ranks the email again.
