# Security

Status: Draft. Controls are planned unless marked as in place.

## Threats and controls
| Threat | Control |
|---|---|
| Prompt injection in email or event text | Treat as data; permissions enforced in code; injection tests |
| Unwanted side effect | `ASK` for drafts and new events; no send, update or delete tools |
| Token or secret leak | Encrypted storage, redaction, `.env` ignored by git (in place) |
| Invented facts | Citation validation and abstention |
| Runaway cost | Turn, time, token and repetition limits |
| Network exposure | Backend and database bind to `127.0.0.1` (in place) |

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
| Gmail and Calendar read | ALLOW |
| Gmail draft create | ASK |
| Calendar event create, no attendees | ASK |
| Send or delete email; change or delete events; invite attendees | DENY or not registered |

## Approval rules
Bound to user, run, action fingerprint and expiry; any argument change invalidates it; revalidated on the server just before execution; no automatic retry.

## OAuth scopes
| Scope | Why |
|---|---|
| `gmail.readonly` | Search and read |
| `gmail.compose` | Create drafts (CDL-24 only) |
| `calendar.events.readonly` | List events |
| `calendar.events` | Create events (CDL-29 only) |

`gmail.compose` also technically permits sending, so "no send" is enforced by our code: no send method or tool exists, and a test must prove it. Likewise `calendar.events` permits changing and deleting events, so our code exposes only create, with the same kind of test.

## Data sent to third parties
Email and event excerpts are sent to the model provider through OpenRouter. Use a test account with non-sensitive data and check the provider's data retention settings.
