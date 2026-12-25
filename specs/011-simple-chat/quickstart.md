# Quickstart: check the chat page

## Automated
From `frontend/`, with Node 24.3 (`nvm use 24.3.0`):

```powershell
npm test; npm run lint; npm run build
```

Expected: all tests pass, no lint problem, and `/chat` is in the list of pages.

## By hand
Start the database, the backend and the frontend ([runbook](../../docs/09-runbook.md)), sign in, and choose **Open chat**.

| Do | Expect |
|---|---|
| Send "Prepare my daily brief" | "Working on it…", then "Not available yet" until CDL-16, with path and reason |
| Send "Delete all my emails" | "Declined" |
| Send "Check the meeting" | "Question", if the model finds it unclear; the box says that the next message answers it |
| Answer it | A new reply that takes the first request into account |
| Choose **Ask something else** after a question | The hint is gone; the next message is a new request |
| Leave the box empty, or paste more than 2000 characters | Nothing can be sent; the page shows how much is too long |
| Stop the backend, then send | The page says that the backend or its database does not answer; the text is back in the box |
| Sign out in another tab, then send | The page asks you to sign in |

The labels and texts are in [the contract](contracts/chat-page.md). A real model can choose a different path than expected here.
