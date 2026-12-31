# GmailSignals

[Back to the index](../../README.md)

[GmailSignals.java](../../../../backend/src/main/java/com/claudeduet/connectors/gmail/GmailSignals.java) · `@Component`

## 1. Purpose

- Exists to: learn from Google that something changed in the mailbox.
- Solves: the app does not have to ask Gmail again and again.

## 2. Responsibilities

1. Register the mailbox for signals.
2. Wait for signals of the Pub/Sub subscription and confirm them.
3. Get the access token of the service account from its key file.

## 3. Key Methods

| Method | What it does |
|---|---|
| `isConfigured()` | Topic, subscription and key file are set |
| `register()` | Gmail `users.watch` for the inbox; Google forgets it after 7 days |
| `await()` | Waits up to `app.watch.longest-wait`; true when there was a signal |

### Example

```text
await() → false   nothing for a minute
await() → true    3 signals together, all confirmed, contents not read
```

## 4. Dependencies

- Uses: `GoogleCalls`, `RestClient`, settings `app.watch.*`.
- Called by: `SignalListener`.
- Collaborates with: Google Cloud Pub/Sub, a pull subscription.

## 5. Position in Workflow

- Called when: the listener starts, once a day, and all the time in between.
- Gets data from: Google.
- Gives data to: `SignalListener`: only yes or no.

## 6. Important Notes

- Business rules: a signal is untrusted: its content is never read and it only starts a check (constitution 5.1.0). Registering changes no email.
- Design patterns: adapter, long polling.
- Things to be careful about: the key file is a secret and is never logged. After a 401 the token is forgotten and asked for again.

## 7. My Understanding

It is the door bell: it says that somebody rang, not who.
