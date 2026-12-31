# UI Design

Status: the home page (backend status, Google connection) and a chat page at `/chat` with one lasting conversation (CDL-42, CDL-52) exist; CDL-26 adds the rest.
Labels and messages of the chat page: [contract](../specs/011-simple-chat/contracts/chat-page.md).
A calm three-column chat layout in the style of Claude Duet, with this project's own name and icon (no Anthropic logo).

## Main screen
```text
┌──────────────┬────────────────────────────────────┬──────────────────────┐
│ + New task   │          ┌───────────────────────┐ │ Progress             │
│              │          │ Prepare my daily brief│ │  ✔ Choose pattern    │
│ Recent       │          └───────────────────────┘ │  ✔ Read Gmail        │
│ • Daily brief│ ▸ Workflow · 3 tool calls          │  ✔ Read Calendar     │
│ • Alpha mtg  │ Here is your brief.                │  ● Write summary     │
│ • Review     │ Priorities                         │ Sources              │
│              │  • Reply about the budget    [E1]  │  E1 Budget question  │
│              │ Meetings                           │  C1 Project Alpha    │
│              │  • 10:00 Alpha sync          [C1]  │ Run details          │
│              │ ┌────────────────────────────────┐ │  Route and reason    │
│              │ │ Ask anything…              [↑] │ │  Status · cost · time│
│              │ └────────────────────────────────┘ │                      │
└──────────────┴────────────────────────────────────┴──────────────────────┘
```

## Components
| Component | Behaviour |
|---|---|
| Task list | Past runs; this is the run history |
| Conversation (CDL-42, CDL-52) | One request, one result. Every message knows the last 5 exchanges. The latest conversation is shown again after a reload; a message without a reply gets the label "No reply" |
| New conversation (CDL-52) | A button above the messages; the next message knows nothing of the old conversation. Typed text stays |
| Interrupted question (CDL-31, built) | Stays in the conversation with a restart icon (↻) below it, also after a reload. The icon continues the run from its last finished step |
| Message from the app (CDL-47) | Appears in the conversation with the label Urgent, Hourly update or Notice, its time and its sources. New ones are marked "New" until the next load. Never changes typed text or the place to which the user scrolled. After "New conversation" only a line with a button says that there is one |
| Reply to a message (CDL-49) | The user picks a message; the next request answers it |
| End-of-day review (idea, CDL-48) | A numbered list of today's calendar items; the user answers in plain words |
| Proposed event (idea, CDL-51) | A message with the exact event, the events that overlap and the source email; buttons Create and Skip |
| Progress | Polls the run about once a second; streaming only if time allows |
| Sources (CDL-18, built) | A numbered list below the reply. A click shows exactly the passage behind the answer and a link to Gmail, or says that the email is gone. Text only |
| Helpers of a review (CDL-23, built) | One short line for each helper below the path: what it read, how many findings, how long, or why it did not finish. Also after a reload |
| Approval card | Inline: reply (recipient, subject, full text) or event preview, expiry, **Approve and send** (for an event: **Approve and create**) / **Deny**. The text of a reply can be edited on the card. A new email (CDL-56, built) says "A new email will be sent to this address with this content"; its subject can be edited too, its address not. It stays open while other tasks run, and shows its result after the decision. A card with events (CDL-29, built) lists up to 5, each with a checkbox, its source email, and title, date, start, end and place that can be changed; it marks a default end time, names events that overlap and does not stop the user, and shows the result of each event. An event that the user described (CDL-58, built) says "From your message in the chat" instead of a source email; after a correction in the chat a new card appears and the old one says that it was replaced |
| Run details | Recommended and selected pattern, reason, tool calls, stop reason, cost |
| Memory page | Remembered senders with source and date; edit and delete (CDL-37) |
| Cost and feedback | Cost per run and per day; rate a result (CDL-35) |
| Documents page | Upload `.md` or `.txt`, list, delete (idea, CDL-39) |

## Event from an email (CDL-29) or from the user's message (CDL-58)
```text
┌───────────────────────────────────────┐
│ Create these events?                  │
│ [x] Title [Project Alpha meeting    ] │
│     Start [16/01/2027 10:00] Saturday │
│     End   [16/01/2027 11:00]          │
│     (60 minutes, default)             │
│     Place [Room 3                   ] │
│     Overlaps: Design review 10:30     │
│     Source: email from Lan            │
│ [x] Move: Beta meeting                │
│     Old time: Wed 13/01/2027 09:00    │
│     New start [14/01/2027 14:00]      │
│     New end   [14/01/2027 15:00]      │
│     Source: email from Nam            │
│    [ Approve changes ]      [ Deny ]  │
└───────────────────────────────────────┘
```
The button says **Approve and create** for new events, **Approve and move** for moves and **Approve changes** for both (CDL-57). Title and place of a moved event cannot be edited.

## States
Empty, running, `COMPLETED`, `PARTIAL` (names the missing source), `WAITING_APPROVAL`, `FAILED`, `LIMIT_REACHED`.

## Out of scope
Files other than `.md` and `.txt`, model picker, settings page, charts.
