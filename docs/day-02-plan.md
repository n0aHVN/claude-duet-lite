# Day 2: Google sign-in and persistence

Status: Planned. Ticket: CDL-8 in the [backlog](backlog.md), 2 h.

## Definition of done
- [ ] A local user can authenticate with Google.
- [ ] Tokens are encrypted at rest and never logged or put in prompts.

## Prerequisites (manual, about 30 min)
- [ ] Google Cloud project with the Gmail API and Google Calendar API enabled.
- [ ] OAuth consent screen in testing mode, with a test account that holds no sensitive data.
- [ ] OAuth client of type **Web application**, with redirect URI
      `http://localhost:8080/login/oauth2/code/google`.
- [ ] `.env.example` copied to `.env`, with `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` filled in.
      Do this yourself and do not paste the values into a chat.

## Steps
| # | Work | Time |
|---|---|---:|
| 1 | Spec and plan with Spec Kit, covering CDL-8 to CDL-11 | 25 min |
| 2 | Flyway migration: `app_user`, `oauth_credential`, `run`, `span` ([data model](04-data-model.md)) | 15 min |
| 3 | Google sign-in with Spring Security ([API](05-api-spec.md)) | 25 min |
| 4 | Encrypted token storage, with the key in `.env` ([security](06-security.md)) | 15 min |
| 5 | Tests, one real sign-in, docs, commit | 10 min |

Step 4 adds a key name to `.env.example`; put its value in `.env` yourself.

## Decisions
- Request only `openid`, `email`, `profile`, `gmail.readonly` and `calendar.events.readonly`.
  `gmail.compose` waits for CDL-24, which means consenting again then.
- One local user: no registration or roles.
- Automated tests use a fake Google. Only the final sign-in uses the test account.

## How to run it
In a new Claude Code chat:

```
/speckit-specify Connectors and MCP, tickets CDL-8 to CDL-11 in docs/backlog.md. Read-only Google scopes for now, one local user, tokens encrypted at rest.
```

Then `/speckit-plan`, `/speckit-tasks` and `/speckit-implement`. Today, implement the CDL-8 tasks only.
See the [spec workflow](spec-workflow.md).

## Tests
- Encrypt and decrypt round trip; the stored value is not the plain token.
- Migration applies to an empty database.
- Protected endpoints reject a user who is not signed in.
- No token appears in logs.

## Risks
| Risk | Handling |
|---|---|
| Cloud console setup takes longer than expected | Steps 1, 2 and 4 do not need it |
| In testing mode, Google sign-in expires after 7 days | Sign in again |

## Results
| Check | Result |
|---|---|
| `mvnw.cmd verify` | Not run |
| Real Google sign-in | Not run |
| Token stored encrypted | Not checked |
