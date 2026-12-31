# Research: Email Watch

Decisions for [plan.md](./plan.md). All facts about the code were read in the repository on 2026-12-30.

## R1. Signals and timer

- **Decision**: `GmailSignals` calls `users.watch` for the label INBOX and waits with the REST call `subscriptions.pull`, which stays open until a
  signal comes; after 60 seconds without one it asks again. `SignalListener` does this in a thread of its own, because it would block the
  scheduler of Spring. All signals that wait are taken together, confirmed at once, and lead to one check.
- The hourly message is a `@Scheduled` method in `UpdateTimer`, with a cron expression at minute 0 in the user's time zone. It takes the same lock
  as the check (FR-010). Both classes exist only when `app.watch.enabled` is true.
- **After a signal without new email** the check searches once more after 10 seconds, because the search of Gmail may lag behind the signal.
- **Again after a minute** when email was left open: a failed ranking, a failed read or an urgent message that could not be written.
- **Registering**: at each start, after connecting Google and once a day. It ends after 7 days. `gmail.readonly` is enough. Nothing is saved.
- **Rationale**: checked in Google's documents on 2026-12-30: a pull subscription works, a signal holds only mail address and history number, and
  registering sends a first signal at once.
- **Alternatives**: see [ADR 0016](../../docs/adr/0016-gmail-signals-through-pubsub.md). The history of Gmail would name the new emails exactly, but needs one
  more tool and a second way when the history is too old.

## R2. When it is a catch-up

- **Decision**: `SignalListener` remembers in memory when it last asked Pub/Sub, also without success. Without a remembered time, or with one older
  than 15 minutes, the next check is a catch-up and runs without a signal. The hourly message does nothing until it is done.
- **Rationale**: after a start the memory is empty, and after sleep it is old. A quiet inbox and a failing Google still count as listening, so
  they cause no catch-up, as the spec says. No column is needed.

## R3. Finding new email

- **Decision**: `gmail_search_messages` for received email since `checked_until`, with 2 minutes of overlap, never before the very first check and
  never more than 24 hours back. References go to `email_triage`; a known reference is ignored. `checked_until` moves in the same
  transaction.
- **More than 20 in a normal check**: the search gives the newest 20 only. Code halves the period until everything in its older part
  fits, and moves `checked_until` only to the end of that part. The next check follows at once and goes on from there, so the oldest come first and nothing
  is skipped.
- **Catch-up**: up to 5 searches, each ending where the oldest found email begins, so the newest 100 are read.
- **Alternatives**: paging in the tool or Gmail's history API would change the connector for a rare case.

## R4. One email is ranked once

- **Decision**: the steps "open, rank, keep" move from `BriefWorkflow` into `EmailPriorities`, used by both. A new email first takes a kept
  priority of today's rubric. Once an email has a priority, its row says `WAITING`, and later steps use the kept priority whatever its
  date.
- **Rationale**: the version of the rubric holds the date, so an email found at 23:50 would otherwise be ranked again after midnight.
- **Alternatives**: a copy of the steps in `watch` would drift from the brief.

## R5. A run for each check

- **Decision**: a check creates a run without a request before its first tool call, because `ToolExecutor` needs one. Found nothing: the run
  is deleted. Called a model without a message: the run stays, without a conversation. Otherwise the same run becomes the message: it gets
  text, sources and the conversation. A failed check keeps its run with the error code. A deleted run leaves one log line with the number of
  searches, and `docs/06-security.md` names this exception to "every call is recorded".
- **Rationale**: ranking and message share cost and time in one record (FR-029). many empty records a day would hide the useful ones.
- **Catch-up with more than 20 emails**: one run for each 20 emails, so that each keeps the limits of a run. The last one becomes the message.

## R6. Exactly one report

- **Decision**: one transaction saves the end of the run, its sources, the conversation, and `DONE` for the reported emails. The update
  counts only rows that are still open; when none is left, for example after disconnecting, no message is written.
- After a stop the rows are still there. The catch-up ranks those without a priority, reports the urgent ones and closes the others. Open
  runs of the timer are ended as interrupted; they are never offered for continuing.

## R7. Existence of an email

- **Decision**: `gmail_get_message` for each email directly before a message, also before a notice that names emails. The connector asks Gmail and uses the kept text. `NOT_FOUND`
  also covers the trash: the row becomes `DONE` without a report. Another error stops the message, and the rows wait for the next step.

## R8. Texts and language

- **Decision**: code builds urgent messages, notices and the fallback list, in English or Vietnamese. It takes the language of the newest message
  that the user typed: Vietnamese letters mean Vietnamese, otherwise English. The same choice tells the model its language.
- **Rationale**: there is no request whose language could be used. The text of that message is not sent along.

## R9. Kind of a message

- **Decision**: the stop reason names it: `URGENT_EMAIL`, `HOURLY_UPDATE`, `WATCH_NOTICE`. A check without urgent email ends with `NOTHING_URGENT`.
- **Rationale**: the page already chooses its labels by the stop reason.

## R10. Failures

- **Decision**: `email_watch.last_error_code` holds the failure that was reported last. A new failure writes one notice; the same one is
  silent. Success of that part clears it: a read clears an error of Gmail, a ranking one of the model, an answer of Pub/Sub one of the signals.
  Pub/Sub counts as failed after 5 minutes without an answer, or at once when the setup is missing or refused.
- A failed ranking adds one try to each email of that call. After 3 tries the row is `FAILED`: the next hourly message lists it, or a notice when
  it came from a catch-up.

## R11. New messages on the page

- **Decision**: the page asks every 5 seconds, only while it is visible. A new message is added at the end, or, while the user's own message is
  on its way, directly before it. So the rules for replies and failed sends, which look at the last message, stay as they are.
- **Alternatives**: server-sent events would need a connection through the Next.js server for one user and one message an hour.

## R12. Replies (CDL-49)

- **Decision**: the context holds the 5 newest exchanges as today, and up to 2 newest app messages next to them, in order of time. While the app
  waits for an answer or a card is open, app messages stand before the exchanges. A picked message always stands last, so "it" is its email, and the
  user's message then does not count as the answer to an open question.
  `run.previous_run_id` records the pick, so a continued run finds it again.
- An app message has no typed text. Everything that searches the user's own words (`TypedAddresses`, `NewEmailWorkflow`, `OwnEventWorkflow`)
  reads only runs with a request (FR-035).
- **Alternatives**: a new relation in the prompt for reading a request; not needed, because the model already names items by label.
