# Runbook

## Prerequisites
JDK 21, Node 20.9+ (the repo pins 24.3.0 in `frontend/.nvmrc`), Docker Desktop. Maven is not needed; use the wrapper.

## Run (PowerShell, from the repository root)
```powershell
docker compose up -d                              # PostgreSQL on localhost:5433
cd backend;  .\mvnw.cmd spring-boot:run           # terminal 1, http://localhost:8080
cd frontend; nvm use 24.3.0; npm install; npm run dev   # terminal 2, http://localhost:3000
```

## Check
```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
cd backend;  .\mvnw.cmd verify       # needs Docker (Testcontainers)
cd frontend; npm run lint; npm run build
```

## Configuration
Copy `.env.example` to `.env` and fill in these values. The backend does not start without them.

| Name | Where it comes from |
|---|---|
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Google Cloud web client, see [Day 2](day-02-plan.md) |
| `TOKEN_ENCRYPTION_KEY` | Create it once with the command below |

```powershell
$b = New-Object byte[] 32
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
[Convert]::ToBase64String($b)
```

If the encryption key is lost or changed, sign in with Google again.
Always open the app as `localhost`, not `127.0.0.1`; the sign-in cookie depends on it.

## Run without a Google account
From `backend/`, `.\mvnw.cmd spring-boot:test-run` starts the backend with a throwaway database and a
fake Google that signs in a synthetic user. No `.env` file is needed.

## Operations (planned, CDL-35)
Not built yet. This section will hold tested commands for:
- turning off every model call with one setting
- going back to the previous prompt version
- reading cost per run and per day, and the daily cap
- owner, pinned model, monitoring and feedback

## Stop
`Ctrl+C` in each terminal, then `docker compose down` (`-v` also deletes the database).

## Troubleshooting
| Symptom | Fix |
|---|---|
| `failed to connect to the docker API` | Start Docker Desktop and wait |
| Next.js refuses to start on old Node | `nvm use 24.3.0` (may need an elevated terminal) |
| Home page says `unreachable` | Start the backend; check port 8080 |
| `Client id of registration 'google' must not be empty` | Fill in the Google values in `.env` |
| `TOKEN_ENCRYPTION_KEY must be 32 random bytes` | Create the key as shown above |
| Google says `redirect_uri_mismatch` | Register `http://localhost:8080/login/oauth2/code/google` exactly |
| Database authentication fails | Make sure `DB_PORT` is 5433, not a locally installed PostgreSQL on 5432 |
