# Security

Status: Draft. Controls are planned unless stated.

## Threats and controls
| Threat | Control |
|---|---|
| Prompt injection in email or event text | Treat as data; permissions enforced in code; injection tests |
| Unwanted side effect | `ASK` for drafts; no send or delete tools |
| Token or secret leak | Encrypted storage, redaction, `.env` ignored by git (in place) |
| Invented facts | Citation validation and abstention |
| Runaway cost | Turn, time, token and repetition limits |
| Network exposure | Backend and database bind to `127.0.0.1` (in place) |

## Permission matrix
| Action | Decision |
|---|---|
| Gmail and Calendar read | ALLOW |
| Gmail draft create | ASK |
| Send, delete, calendar write | DENY or not registered |

## Approval rules
Bound to user, run, action fingerprint and expiry; any argument change invalidates it; revalidated on the server just before execution; no automatic retry.

## OAuth scopes
| Scope | Why |
|---|---|
| `gmail.readonly` | Search and read |
| `gmail.compose` | Create drafts (CDL-24 only) |
| `calendar.events.readonly` | List events |

`gmail.compose` also technically permits sending, so "no send" is enforced by our code: no send method or tool exists, and a test must prove it.

## Data sent to third parties
Email and event excerpts are sent to the model provider through OpenRouter. Use a test account with non-sensitive data and check the provider's data retention settings.
