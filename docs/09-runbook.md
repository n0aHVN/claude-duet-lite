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
Optional: copy `.env.example` to `.env`. The defaults work for local development.

## Stop
`Ctrl+C` in each terminal, then `docker compose down` (`-v` also deletes the database).

## Troubleshooting
| Symptom | Fix |
|---|---|
| `failed to connect to the docker API` | Start Docker Desktop and wait |
| Next.js refuses to start on old Node | `nvm use 24.3.0` (may need an elevated terminal) |
| Home page says `unreachable` | Start the backend; check port 8080 |
| Database authentication fails | Make sure `DB_PORT` is 5433, not a locally installed PostgreSQL on 5432 |
