# Security

Status: Draft. Controls are planned unless marked as in place.

## Threats and controls
| Threat | Control | Remaining risk |
|---|---|---|
| Prompt injection in email or event text | Treat as data; permissions enforced in code (in place); injection tests | A summary can still be misleading |
| Unwanted side effect | `ASK` for sending a reply and for new events; no update or delete tools | The user approves without reading |
| Private data leaves by a sent reply (CDL-55) | Only to the sender of the chosen email, taken by code; one approval of the exact recipient, subject and text | The user approves without reading; a stranger who wrote first gets the reply |
| Private data leaves by a new email (CDL-56) | Only to an address that the user typed; the text is written without emails, events or answers of the app; one approval of the exact content | A mistyped address; text that the user copied from somebody else |
| Token or secret leak | Encrypted storage, redaction, `.env` ignored by git (in place) | Someone with full access to this computer |
| Invented facts | Citation validation, abstention and a completion check in code (in place) | A real source quoted out of context |
| Runaway cost | Turn, time, token, cost and repetition limits; daily cap; off switch (CDL-35) | Spending up to the cap |
| Network exposure | Backend and database bind to `127.0.0.1` (in place) | Other programs on this computer |
| Fake meeting email creates an event (CDL-29) | The app only prepares the event; one approval of the exact details, with the source email shown | A convincing fake is approved |
| Fake email moves a real event (CDL-57) | Code finds the event; only own events without guests; the card shows sender, old and new time; only the time changes, nothing is deleted | A convincing fake is approved; the user can move the event back |
| Hidden instructions in a project document (ideas CDL-30, CDL-39) | Chunks are data in the user turn; type and size limits on upload | A wrong fact in a document is quoted |
| Injection that stays in memory (CDL-37) | Email text alone cannot write memory; source and date kept; user can delete | A wrong entry until the user removes it |
| An email makes the app send a false urgent message (CDL-47) | Ranked by content, not by its own claims; a message is the only result and it names the source; no tool call follows | A convincing fake is reported as urgent |
| A false or repeated signal through Pub/Sub (CDL-47) | Its content is ignored; it only starts one search in Gmail. The key of the service account may only read this subscription, and its key file is not in git | Extra searches |
| Email text in an earlier reply reaches the step that describes the message (CDL-52) | Data in the user turn; code checks every item and selects the path; only providers that keep no data | A misleading reply influences the next answer |
| Email text returns as context when the user replies (CDL-49) | The message is untrusted data in the user turn; permissions and approval stay the same | A misleading summary influences the answer |
| A rule hides an important email (idea CDL-50) | Saved only after confirmation with a warning; the address is compared, not the name; can be deleted | Security alerts of a muted sender are not seen |
| A fake meeting email leads to a proposed event in the chat (idea CDL-51) | One fixed calendar read, started by code; nothing is created without approval of the exact details; the source email is shown | A convincing fake is approved with one click |
| Untrusted worker output (CDL-21) | Code checks sources and quotes of each finding (in place); findings are data and start nothing | A real quote with a misleading statement |

## Sign-in and sessions (CDL-8, in place)
- Refresh token encrypted with AES-256-GCM; access tokens in memory only; no Google tokens in sessions.
- One Google account, enforced by the database. A second account is rejected and its access revoked.
- A browser session ends 7 days after its last use, checked on the server, and survives restarts.
- Sign out ends one session. Disconnect deletes the stored keys, ends all sessions and asks Google to
  revoke access.
- Every change needs a CSRF token; the cookie is `HttpOnly` and `SameSite=Lax`.
- Accepted risk: anyone using the same Windows account and browser within the 7 days is signed in.

## Tool calls (CDL-11, in place)
- `/mcp` accepts only a random secret that is made at each start; a browser session does not open it.
- `ToolPolicy` holds the list of actions in code: `ALLOW`, `ASK`, and everything else is forbidden. `ToolExecutor` asks it first,
  then checks arguments, run and Google access, and records every call, also refused ones (CDL-17, in place).
- An `ASK` action does not run for a model. The only ones are `gmail_send_reply`, `gmail_send_new`, `calendar_create_event` and `calendar_move_event` (CDL-55, CDL-56, CDL-29 and CDL-57, in place): they run through `ToolExecutor.callApproved`
  after the user pressed the button, and no model sees them.
- The recipient of a new email is selected by code (`TypedAddresses`) from the messages of the user, and checked again before the sending. The
  model that writes it gets no email, event or answer of the app; a test searches its prompt for marked mailbox text (CDL-56, in place).
- An event (CDL-29, in place) starts from text of an email, so its values are shown in full on the card with the email they come from. Code
  checks them, creates only what is ticked, never adds guests (`calendar_create_event` has no field for them) and never tells anyone. An email
  that a model marked as suspicious gives no event. The brief needs no new permission: without `calendar.events` it only says so.
- Moving an event (CDL-57, in place): code finds it (`EventToMove`), and only one that the user created, without guests and not repeated, can be
  on the card. The request holds only start and end, and the version of the event on the card: Google refuses it when the event has changed since. No tool deletes an event.
- An event from the user's own message (CDL-58, in place) needs no email. The model that reads it gets only what the user typed: no email,
  no event and no answer of the app; a test searches its prompt for marked mailbox text. Code drops words that the user did not write.
- `CompletionCheck` decides in code whether a run may end as `COMPLETED`: never without a read source (CDL-17, in place).
- The user comes from the run, never from the arguments, which a model writes.
- Each worker of a review has its own tools: the Email Worker the two of Gmail, the Calendar Worker the one of the calendar. A tool of the
  other one is refused with `PERMISSION_DENIED` and recorded (CDL-21 and CDL-22, in place).
- A test reads the compiled code and fails if it uses any Gmail or Calendar request other than the three reads and the one sending in
  `GmailConnector`.

## The lethal trifecta
An agent becomes dangerous when it has three things at once: private data, untrusted content, and a way to send data out.
Then one email can make it leak the mailbox. This app has the first two by design, so the third one is cut. CDL-55 and CDL-56 (both in place) open it for two cases only: a reply to the sender, and a new email to an address that the user typed. The user approves each one.

| Leg | In this app | Control |
|---|---|---|
| Private data | Gmail and Calendar of the user | Read-only access; the user comes from the run, not from the model |
| Untrusted content | Emails and invitations that anyone can send | Given to the model as data, never as an instruction. This lowers the risk but does not remove it |
| A way to send data out | **Cut**: no tool sends, shares or opens a web address | The tool list is fixed in code and holds three reads; the chat shows replies as plain text, so no link or image is loaded |

In a simple lookup the search values are fixed before any email is read, and there is only one call. So an email cannot
even influence what is read.

The agent (CDL-15) is different: it chooses the next read after it has seen an email. So an email can influence **what is read**,
but only among the three reads of the same user, within the limits of the run. It cannot send anything, reach another user or raise
a limit.

**Proof**
- `ReadOnlyTests`: the compiled code holds no Gmail or Calendar request that sends or changes, and asks only for read access.
- `McpProtocolTests`: the server offers exactly the three read tools.
- `LookupTests`: an instruction in an email causes no second call.
- `AgentTests`: an action that an email asks for, such as sending, deleting or a higher limit, is refused and recorded; the agent goes on with its reads.
- `WorkerTests`: an instruction in an email changes no read and reaches no other worker; the calendar is refused for the Email Worker, emails for the Calendar Worker.
- `ReviewOrchestratorTests`: nothing of one worker is in the prompts of the other one.
- `FindingCheckTests`: an invented source and an invented quote are dropped and counted.
- `Chat.test.ts`: the chat draws a reply without links, images or HTML.

**Remaining risk**
- Excerpts go to the model provider, see [Data sent to third parties](#data-sent-to-third-parties).
- An email can still make an answer wrong or misleading. The user can open each source and see the words behind the answer.
- Opening a source checks the owner of the run and gives the same 404 for an unknown source and one of another user. Only the
  place of a passage is saved with the run; the words come from Gmail each time (CDL-18).
- A reply can contain a web address as text. The user can copy it and open it.
- An email can make the agent open other emails of the user. Their text then goes to the model provider too, and can appear in the answer to this user.
- Sending a reply (CDL-55) or a new email (CDL-56) opens the third leg, and new events (CDL-29) a little. Each one needs an approval of its exact content. A reply goes only to the sender of the chosen email, a new email only to an address that the user typed and without mailbox content, and no event has guests, also when one is moved (CDL-57). See [ADR 0013](adr/0013-send-a-reply-after-approval.md) and [ADR 0014](adr/0014-send-a-new-email-to-a-typed-address.md).

## Permission matrix
| Action | Decision |
|---|---|
| Gmail, Calendar and project-document read | ALLOW |
| Send a reply to the sender of the chosen email (CDL-55) | ASK |
| Send a new email to an address that the user typed (CDL-56) | ASK |
| Calendar event create, no attendees | ASK |
| Move an own event without attendees (CDL-57) | ASK |
| Save a remembered sender | ASK |
| Send any other email; delete email; delete events or change them in another way; invite attendees | DENY or not registered |

## Approval rules
Bound to user, run, action fingerprint and expiry; any argument change invalidates it; revalidated on the server just before execution; no automatic retry. An idempotency key prevents a second email or event after a restart.

In place for replies (CDL-55):
- The database changes a card from waiting to sending once, so two clicks or two tabs send one email.
- The executor compares the fingerprint of what it is about to send with the approved one, and checks user, run and time again.
- The email is read again just before; the recipient must be its sender. Another reply address in the email is ignored.
- Each email carries the ID of its approval in a header. After an unclear answer the app looks for it in the Sent folder and never sends again.
- Recipient and subject are saved as plain text, the text encrypted. All of it is deleted on disconnect.
- **Remaining risk:** a user who approves without reading; a stranger who wrote first and gets a reply; a promise that the model added and the user
  did not notice. The card shows the full text for this reason.

## OAuth scopes
| Scope | Why |
|---|---|
| `gmail.readonly` | Search and read |
| `gmail.send` | Send a reply or a new email (CDL-55 and CDL-56 only). It cannot read, change or delete |
| `calendar.events.readonly` | List events |
| `calendar.events` | Create events (CDL-29) and move them (CDL-57) |

`gmail.send` permits sending to anyone, so "only a reply or a new email to a typed address, only after approval" is enforced by our code, and a test must prove it. Likewise `calendar.events` permits changing and deleting events, so our code exposes only create and move, with the same kind of test.

## Data sent to third parties
A simple lookup sends the beginning of up to 20 emails, or up to 20 events, to the model provider through OpenRouter (CDL-44).
For this call the app accepts only providers that keep no data (`zdr`) and do not train on it (`data_collection: deny`). If
the model has no such provider, the call fails and nothing is sent. The calls before it, which describe the message and give the search values, have the
same rule (CDL-52), because they see earlier replies, and a reply can repeat what an email says.

Checked on 2026-12-27 in OpenRouter's list of providers that keep no data: `upstage/solar-mini-4-5` has Upstage, and
`anthropic/claude-haiku-5.5` has Google and Amazon Bedrock, of which only Google is listed with structured outputs. By default
OpenRouter also counts providers that keep text only to detect abuse; the account setting "ZDR only" excludes them.
The answer itself is stored in the local database, and next to it the sender, subject and time of each email it names, or
title, start and end of an event. These details stay after Google is disconnected. The app also keeps each email
that it has read, encrypted; see below.

The agent sends more: up to 10,000 characters of each email that it opens, with the same rule for every one of its calls (CDL-15).

The rule is the default in code: a prompt is sent without it only when it is on a list of three that never hold mailbox text.
**Gap found on 2026-12-27:** before, the list was the other way round, and the two prompts of the daily brief (CDL-16, CDL-19) were missing. Briefs until
then could go to a provider that keeps data. Fixed with CDL-31; a test covers it.

## Saved steps and progress files (CDL-31)
- While a run is open, `run_step` holds the model's answers, which can repeat a few words of an email or the search words. They are not encrypted, and are
  deleted when the run ends, on disconnect, and 23 hours after the last step or at the next start.
- `var/progress/` holds a file for each open agent run with states, labels and IDs, never text. Git ignores the folder.
- Only the owner can continue a run, and every repeated read passes the permission check again.

## Kept email (CDL-53)
[ADR 0011](adr/0011-keep-email-text.md) keeps the preview and up to 10,000 characters of each email that the app has read.
- Preview and text are encrypted like the Google token; sender, subject, time and the short reason of a priority are not. Someone with both the database and the key can read it.
- Deleted when Google is disconnected, and when the app wants to use an email that is gone in Gmail.
- **Known limit:** nothing is deleted by age. An email that was deleted in Gmail stays until the app tries to use it. This is accepted for a local demo with one user; CDL-54 (idea) is needed before anybody else uses the app.
- Email text stays out of logs and traces, as before.

## Paths that come later
Later paths will send email, event and document excerpts too. Use a test account with non-sensitive data and check the provider's data retention settings. Each model can have another provider, so check again when a model changes, above all before a free model reads real email.
