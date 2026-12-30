# Research: Send a Reply or a New Email after Approval

## R1. Which pattern writes the reply
- **Decision**: a registered workflow, `email-reply`: find the email, open it, write, save the card.
- **Rationale**: the steps are known, and constitution principle I asks for a workflow then. A model never chooses the next step.
- **Alternatives**: the single agent, as the brief first planned. It would need a tool that prepares a reply next to text of strangers.

## R2. Finding the email
- **Decision**: one email that the conversation names is used directly. Otherwise the model fills in search values, as in a lookup, and code
  searches received email, at most 5 results. No result: say so. One: use it. Several: ask, and save them as sources so that "the first one"
  works as a follow-up.
- **Consequence**: the search part of `DirectLookup` moves to its own class `SearchValues`.
- **Alternatives**: let a model pick among several results. Cheaper for the user, but a wrong pick could answer the wrong person.

## R3. What the model returns
- **Decision**: one call, prompt `reply-writing`, returns an action and a text: `WRITE`, `ASK_WHAT` (the user did not say what to answer),
  `USE_CARD` (the user wrote "yes, send it") or `NOT_POSSIBLE` (another recipient, copy, attachment, later time). Code writes the reply for the
  last three. `USE_CARD` counts only while a card waits.
- **Change of a text**: the current text of the card is part of the input, so "make it shorter" works.
- **Model**: the one for lookups and routing (`OPENROUTER_MODEL_ROUTING`), because it is short and has to follow rules closely.

## R4. Binding the approval
- **Decision**: SHA-256 over user, run, tool, answered email (empty for a new email), recipient, subject and text, with the length before each part. It is made when the
  card is saved. Approve sends the text shown on the page; in one transaction code checks its length, saves it with a new fingerprint and
  moves the card from `WAITING` to `SENDING`, only if it still waits and is not expired. The tool executor computes the fingerprint again from the
  arguments it is about to use and compares.
- **Rationale**: the conditional update lets exactly one press win. The second check catches a change between approval and sending.

## R5. Sending once
- **Decision**: before the request, a `CHANGE` row with the key `send-email` is inserted into `run_step`. If it is already there, nothing is sent.
  The connector sends without a retry: a new method `sendOnce` next to the reading `send`.
- **Clear failure** (Google refused the request, the permission is missing, the email is gone): state `FAILED`, nothing was sent.
- **Everything else** (time limit, lost connection, server error, also between our own client and server): unclear, see R6.
- **Difference to `StepLog.change`**: that one makes the change when it cannot be found. For an email this would be an automatic second try,
  which the constitution forbids. The method stays for CDL-29 to decide.

## R6. Unclear results
- **Decision**: each reply carries a header `X-Claude-Duet-Approval` with the ID of the approval. After an unclear result code reads the headers of the
  newest 10 sent emails since the attempt and looks for this mark. Found: `SENT`. Not found or not readable: `UNKNOWN`, and the user is asked to
  look in the Sent folder.
- **After a restart**: a card that is still `SENDING` 60 seconds after the approval is checked when the conversation is loaded. Found: `SENT`. The
  list was read and has no mark: `FAILED`, not sent. Google does not answer: `UNKNOWN`.
- **Not while it still runs**: an attempt, with its time limits, ends within 50 seconds, and none starts later than 60 seconds after the approval. The check
  leaves out a card that this process is still sending, so "not sent" is never said about a request on its way.
- **Confirmed on 2026-12-30**: Gmail keeps the header. The `Message-ID` is no alternative, because Gmail can replace it. Fallback: thread and time.

## R7. The message
- **Decision**: built in our code: `From` is left to Gmail, `To`, `Subject`, `In-Reply-To`, `References`, our mark, and a plain text body in UTF-8,
  base64. Line breaks in any header value are refused. The thread ID keeps it in the conversation.
- **Recipient**: the connector reads `From` and `Message-ID` of the answered email again just before sending, and refuses when the address is not the
  approved one or the email is gone. An address must be plain ASCII with one `@`.
- **Alternatives**: a mail library, a new dependency for about 40 lines.

## R8. Who can reach the sending tool
- **Decision**: a new caller `APPROVAL` in `ToolPolicy` has three tools: `gmail_send_reply` and `gmail_send_new` (`ASK`) and `gmail_find_sent` (`ALLOW`). The caller `APP` is
  limited to the three reads. So no agent, lookup, worker or workflow sees or reaches them, and a model that names one is refused and recorded.
- **Approved call**: `ToolExecutor.callApproved` is the only way to run an `ASK` tool. It needs a card in state `SENDING` with a matching fingerprint.

## R9. The permission
- **Decision**: `gmail.send` joins the permissions of the sign-in. Someone who does not grant it can use everything else. The workflow checks it
  first and says what to do, before a card exists.
- **Consequence**: the user connects once more. A stored key keeps its old permissions, so Google is asked with consent while one is missing.

## R10. State of the run and the card
- **Decision**: the run ends as `WAITING_APPROVAL`. The decision ends it again with its result and a short reply, so that a later question such as "Did you
  send it?" is answered from the conversation. An expired card is recognized by its time whenever it is read; no timer is needed.

## R11. A new email: a second small workflow
- **Decision**: a registered workflow, `new-email`, with its own prompt. It shares the card, the approval, the sender, the mark and all states with the reply.
- **Rationale**: a reply reads an email and may use its facts; a new email must never see one. Two workflows with separate input make this easy to test:
  the class that writes a new email has no access to emails, events or the known items of the conversation.
- **Alternatives**: one workflow with a switch. Shorter, but a mistake in one condition would put mailbox text into a free email.

## R12. Who selects the address
- **Decision**: code, never the model. It reads the full addresses in the messages that the user typed in this conversation (at most the 50 newest):
  1. The newest message for this email that holds an address decides (this message, then those that it answers): one address, use it; two or more, ask
     which one; an incomplete one, ask for the full address.
  2. None, and the user changes a waiting card of a new email: keep its address.
  3. None, but a person is named: use an earlier typed address when exactly one fits. It fits when its part before the `@` contains the name, or when the
     message that holds it names the person; upper case and accents do not count. A name with one or two letters must be a
     whole part of the address. An address that answers a question belongs to the message before that question.
  4. Otherwise ask for the address.
- **The model gives only the name**, and code accepts it only when the user wrote it. So neither a model nor an email can bring in an address.
- **Checked again** when Approve is pressed: the address must still stand in a message of the user in this conversation.
- **Form**: one `@`, plain ASCII, a domain with a dot, 3 to 254 characters.
- **Alternatives**: let the model pick from a list of typed addresses. Better with nicknames, but then model output would choose the recipient,
  which the constitution forbids.

## R13. Editing the subject
- **Decision**: Approve sends the shown text, and for a new email also the shown subject. A subject sent for a reply is refused, so it stays the one of the
  answered email.

## R14. Where events are prepared
- **Decision**: one shared step, `MeetingProposals`, with two callers: the brief, after its text is ready, and the workflow `email-event`. In the brief it uses the
  emails that were opened anyway and makes one model call for all of them.
- **The brief is safe**: the step runs last. A model error, a used-up budget or an unreadable calendar gives one line below the finished brief.
- **Without the permission** the step does not start, and the brief gets the line about connecting Google again.
- **Alternatives**: a field for meetings in the fact stage of the brief. One call less, but it changes a measured prompt and does not serve a direct request.

## R15. What the model returns
- **Decision**: values plus the words of the email that they come from (`date_words`, `time_words`). Code checks that these words stand in the email or in
  the message of the user. The prompt has a table of days with weekdays, because small models count dates badly.
- **Zone**: always the one of the user. The model only says whether the email gives its time in another zone; then the time counts as unclear and the app asks.
  Converting is left out for now (owner, 2026-12-30), see the assumptions of the spec.
- **Model**: the one for routing (`OPENROUTER_MODEL_ROUTING`), as for the other short reading steps.
- **Several emails about one meeting**: code keeps the newest email.

## R16. Rules for values
- **Decision**: one class, `EventRules`, checks FR-033 before the card, for the overlap check of the page and again after Approve. Nobody else repeats these rules
  in Java. The page checks only what a form can: nothing empty, end after start.
- **Local times**: the page sends date and time without an offset, and code adds the zone of the event. A time that does not exist on that day is refused.

## R17. The same meeting and overlaps
- **Decision**: for each day with a proposed event code reads the calendar once (`calendar_list_events`, whole day, at most 20 events). `SameMeeting` applies FR-035:
  same day and same title, or same start and one title word in common. Words that many meetings share, such as "meeting", "call" or "họp", do not
  count; the list already exists in `FindingPairs` and is shared.
- **An incomplete list** (more than 20 events on that day) counts as not readable: nothing is proposed for that day.
- **Repeated** for each event just before its creation. Found: not created, reason `ALREADY_THERE`. Not readable: not created, reason `CALENDAR_UNREADABLE`.
- **Denied or unticked before**: the brief leaves out a meeting whose source email and start, or source email and title, are on an earlier card where it was denied
  or unticked. A direct request ignores this.

## R18. Creating once
- **Decision**: code chooses the ID of the event: `cdl`, the approval ID without hyphens and the position on the card. Google allows the letters a to v and
  digits, and refuses a second event with the same ID (409). Before the request a `CHANGE` row `create-event-N` is inserted; if it is there, nothing is sent.
- **Unclear answer**: read the event by this ID. Found: created. Not found or not readable: not known, and the user is asked to look in the calendar.
  After a restart, as in R6: not found counts as not created. So no mark in the event is needed, as it was for emails.
- **The request**: main calendar, `sendUpdates=none`, and only title, start, end, zone, location and description. The connector has no parameter for guests.
- **Several events** go out one after the other. After 60 seconds no further one starts; the rest counts as not created.
- **Checked on 2026-12-30** in Google's API description: rules for IDs, values of `sendUpdates`, and which permission each call needs.
- **Alternatives**: a batch request. Faster, but a lost answer would leave all events unclear.

## R19. Binding a list
- **Decision**: each event has a fingerprint over user, run, tool, position, source email and all its values. The fingerprint of the approval covers the
  fingerprints of the ticked events in their order. Approve saves the shown values and ticks with new fingerprints in the same update that moves
  the card from `WAITING` to `SENDING`. The executor compares both before each request.

## R20. The run of a brief with a card
- **Decision**: the run waits, and its reply stays the brief. A decision adds one line to the reply instead of replacing it. A brief with a missing source ends as
  `PARTIAL` after every decision, because the source is still missing; the approval row remembers this.
- **Which card replaces which**: an email card replaces an email card. The card of a brief replaces the waiting card of an earlier brief. A card of a direct request
  replaces nothing.

## R21. Permission
- **Decision**: `calendar.events` in addition to `calendar.events.readonly`. The user signs in again once, for both tickets.
- **Alternative**: `calendar.events.owned` is narrower and would be enough for the main calendar. ADR 0006 and 0015 name `calendar.events`, so it stays; a change
  later needs one line and a new sign-in.

## R22. Moving an event (CDL-57)
- **Finding it**: code reads the days of the old time when the email names it, otherwise searches the title words from today to one year ahead (tool `calendar_search_events`, one search for each of up to 5 words). `SameMeeting` decides which
  events fit. The list must be complete. None: a normal new event. Several: the app names them and asks; the email is read again without the answer, and code matches the answer
  with the day and time of these events, because a model could take that time for the new one. One: then the event is read by ID for the facts that the list does not give: created by
  the user (`creator.self`), guests, repeated, all day, and its version (`etag`).
- **Also**: an old day in the past means a new event; an event that has the new time already means nothing to do; when the calendar cannot be read, or the event must not be moved, the app names both times.
- **Changing it**: a patch with only `start` and `end`, `sendUpdates=none` and the header `If-Match` with the version of the card. Google answers 412 when the event has
  changed since, and then nothing happens. This is FR-047 without a gap between reading and changing.
- **Unclear answer**: read the event again. New time: moved. Old time or not readable: not known.
- **Alternative**: delete and create. Can lose the meeting halfway, and the constitution forbids deleting.

## R23. An event from the user's own message (CDL-58)
- **Decision**: a workflow of its own, `own-event`, with its own prompt `own-event-reading`. It gets only messages that the user typed: the newest one, those before it that led to a question of the
  app, and the events on waiting cards that came from such messages. It never gets a reply of the app, an email or the calendar (FR-048). The rest is reused: `MeetingProposals`, `EventRules`,
  `SameMeeting`, the card and `EventMaker`.
- **Checks in code**: the words for day, time, title and place must stand in the typed messages, as in R15. Code counts "today", "tomorrow" and a weekday alone, such as "on Friday", itself: the next
  such day after today. Small models often count these wrong.
- **Not possible**: the model marks a repeated or all-day event; code declines that one and says why.
- **Alternative**: give the message to `meeting-reading` as if it were an email. No new prompt, but its rules speak about senders and sending days, and it knows no corrections.

## R24. An email first when nothing else is said (CDL-58)
- **Decision**: when the newest message gives neither day nor time and answers no question, `own-event` calls the search of `email-event` once. An email with a meeting that fits is used from there on as in story 6.
  No email, no meeting in it, or an unreadable mailbox: the app asks for day and time. Several emails: it asks which one.
- **Order**: the message is read before the search, so a request with a day or time never touches the mailbox.

## R25. Correcting a card in the chat (CDL-58)
- **Decision**: the model gives the label of the waiting event and only the values that change; code merges them into the old values. A new start keeps the length. Then the event is checked as a new one.
  The other events of that card are copied as they were prepared.
- **Replacing**: the draft names the card that it replaces. That card becomes `REPLACED` in the same transaction that saves the new one. When the corrected value fails a check, nothing is saved and the old card stays open.
- **Unclear**: with several waiting events and no clear one, the app asks. Changes that the user typed on the card but did not approve are lost, as everywhere.
- **Cards from an email** are corrected on the card only: their values would bring email text to this model.
