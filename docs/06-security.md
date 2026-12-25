# Security

Status: Draft. Controls are planned unless marked as in place.

## Threats and controls
| Threat | Control | Remaining risk |
|---|---|---|
| Prompt injection in email or event text | Treat as data; permissions enforced in code; injection tests | A summary can still be misleading |
| Unwanted side effect | `ASK` for drafts and new events; no send, update or delete tools | The user approves without reading |
| Token or secret leak | Encrypted storage, redaction, `.env` ignored by git (in place) | Someone with full access to this computer |
| Invented facts | Citation validation and abstention | A real source quoted out of context |
| Runaway cost | Turn, time, token, cost and repetition limits; daily cap; off switch (CDL-35) | Spending up to the cap |
| Network exposure | Backend and database bind to `127.0.0.1` (in place) | Other programs on this computer |
| Fake meeting email creates an event (CDL-29) | The app only prepares the event; one approval of the exact details, with the source email shown | A convincing fake is approved |
| Hidden instructions in a project document (CDL-30, CDL-39) | Chunks are data in the user turn; type and size limits on upload | A wrong fact in a document is quoted |
| Injection that stays in memory (CDL-37) | Email text alone cannot write memory; source and date kept; user can delete | A wrong entry until the user removes it |
| Untrusted worker output (CDL-21) | Parent validates source IDs and ignores instructions | Incomplete findings |

## Sign-in and sessions (CDL-8, in place)
- Refresh token encrypted with AES-256-GCM; access tokens in memory only; no Google tokens in sessions.
- One Google account, enforced by the database. A second account is rejected and its access revoked.
- A browser session ends 7 days after its last use, checked on the server, and survives restarts.
- Sign out ends one session. Disconnect deletes the stored keys, ends all sessions and asks Google to
  revoke access.
- Every change needs a CSRF token; the cookie is `HttpOnly` and `SameSite=Lax`.
- Accepted risk: anyone using the same Windows account and browser within the 7 days is signed in.

## Permission matrix
| Action | Decision |
|---|---|
| Gmail, Calendar and project-document read | ALLOW |
| Gmail draft create | ASK |
| Calendar event create, no attendees | ASK |
| Save a remembered sender | ASK |
| Send or delete email; change or delete events; invite attendees | DENY or not registered |

## Approval rules
Bound to user, run, action fingerprint and expiry; any argument change invalidates it; revalidated on the server just before execution; no automatic retry. An idempotency key prevents a second draft or event after a restart.

## OAuth scopes
| Scope | Why |
|---|---|
| `gmail.readonly` | Search and read |
| `gmail.compose` | Create drafts (CDL-24 only) |
| `calendar.events.readonly` | List events |
| `calendar.events` | Create events (CDL-29 only) |

`gmail.compose` also technically permits sending, so "no send" is enforced by our code: no send method or tool exists, and a test must prove it. Likewise `calendar.events` permits changing and deleting events, so our code exposes only create, with the same kind of test.

## Data sent to third parties
Email, event and document excerpts are sent to the model provider through OpenRouter. Use a test account with non-sensitive data and check the provider's data retention settings. Each model can have another provider, so check again when a model changes, above all before a free model reads real email.
