# 0016. Gmail signals new email through Pub/Sub

Status: Accepted (2026-12-30). Built with CDL-47.

## Context
The email watch was planned as a check every 5 minutes, so an urgent email could wait that long. The owner wants it in the chat at once. Gmail does not call a program on a private computer, but it can send a signal to Google Cloud Pub/Sub, and a program can wait there for it. The constitution kept queues out of scope.

## Decision
- **A signal starts the check.** The app registers with Gmail (`users.watch`, inbox only) and waits at one Pub/Sub subscription of the type pull. No public address is needed.
- **Nothing is read from the signal.** It holds the mail address and a number. Code ignores both and looks in Gmail itself, so a false signal can only cause one search.
- **No regular check as a fallback.** Google says that signals are rarely late or lost. The owner accepts this: such an email is found with the next signal or at the next start.
- **Own key for Pub/Sub.** A service account that may only read this one subscription. The user's sign-in gets no new permission. The key file is not in git.
- **Renewed every day** and at each start, because a registration ends after 7 days.
- The hourly message stays on a timer.

## Considered and not adopted
| Option | Why not |
|---|---|
| Check every minute | Simplest, no setup in Google Cloud, 1 to 2 minutes of delay. The owner prefers the signal |
| Signal and a regular check | Safest, and what Google recommends. The owner does not need it for this demo |
| Pub/Sub with the user's own sign-in | No key file, but the permission covers all Pub/Sub resources of the user |
| Signals sent to a web address | Needs a public address |
| A mail connection that stays open (IMAP) | Needs the full Gmail permission, which also allows deleting |

## Consequences
- The owner sets up a topic, a subscription and a service account once ([runbook](../09-runbook.md#gmail-signals-cdl-47)). Without them the watch does not run and says so once.
- The mail address of the user passes through Pub/Sub in the user's own Google Cloud project. Email content does not.
- The constitution changes to 5.1.0: one Pub/Sub subscription is the only exception to "no queues".
- CDL-54 can use the same registration and subscription to hear about deleted email.
