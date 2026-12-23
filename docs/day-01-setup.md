# Day 1: setup (2026-12-23)

## Done
Backend skeleton (Spring Boot 4.2.1, Java 21), frontend shell (Next.js 16.5.3), PostgreSQL compose file, documents, ADRs, [backlog](backlog.md), [Spec Kit workflow](spec-workflow.md).

## Verification
| Check | Result |
|---|---|
| Frontend `npm run lint` and `npm run build` | Passed |
| Frontend with backend off shows `unreachable` | Passed |
| Backend `mvnw test-compile` | Passed |
| `docker compose up -d` | **Not verified** (needs a restart to enable virtualization) |
| Backend `mvnw verify` (context test) | **Not verified** (needs Docker) |
| Health `UP`, Flyway migration, frontend shows `UP` | **Not verified** (needs Docker) |

## Notes
- Settings are in `application.properties`.
- Unused template files can be deleted: `frontend/app/favicon.ico` (so `icon.svg` is used) and `frontend/public/`.
- Virtualization was off (`hypervisorlaunchtype Off`); now `Auto`, effective after restart.

## Day 2 prerequisites (CDL-8)
- A Google Cloud project with the Gmail and Calendar APIs enabled.
- An OAuth consent screen in testing mode with your test account added, and a web OAuth client. Put the ID and secret in `.env`.
- A test Google account with non-sensitive data.
