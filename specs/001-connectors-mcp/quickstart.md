# Quickstart: checking this feature

## Prerequisites
- Docker Desktop running; Node 24 active ([runbook](../../docs/09-runbook.md)).
- Google Cloud setup from the [runbook](../../docs/09-runbook.md#google-cloud-setup).
- In your environment file: `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` and `TOKEN_ENCRYPTION_KEY`.

Create the encryption key once in PowerShell and paste it into the file yourself:

```powershell
$b = New-Object byte[] 32
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
[Convert]::ToBase64String($b)
```

## Automated checks (no Google account)

From `backend/`: `.\mvnw.cmd verify`. From `frontend/`: `npm run lint` and `npm run build`.

## Manual checks (CDL-8)

Start the database, backend and frontend, then open `http://localhost:3000`.

| # | Do | Expect |
|---|---|---|
| 1 | Sign in and allow both permissions | Connected; Gmail and Calendar granted |
| 2 | Restart the backend and reload | Still signed in |
| 3 | Sign out and reload | Asked to sign in; signing in again needs no new consent |
| 4 | Sign in with another test account | Rejected, `account_mismatch` |
| 5 | Disconnect | Signed out; access gone from your Google account's connected apps |
| 6 | Sign in, unticking Calendar | Calendar shown as missing |

Stored token check, which must show unreadable bytes:

```powershell
docker compose exec postgres psql -U duet -d duet -c "select left(encode(encrypted_refresh_token,'hex'),24), status from oauth_credential"
```

## Live reads (CDL-9 to CDL-11)

With an account connected, from `backend/`: `.\mvnw.cmd test "-DexcludedGroups=" "-Dgroups=live"`. It prints counts only,
never email or event content.

Contracts: [REST](contracts/rest-api.md), [MCP tools](contracts/mcp-tools.md).
Tables: [data model](data-model.md).
