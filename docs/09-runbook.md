# Runbook

## Prerequisites
JDK 21, Node 20.9+ (the repo pins 24.3.0 in `frontend/.nvmrc`), Docker Desktop. Maven is not needed; use the wrapper.

## Run (PowerShell, from the repository root)
`.\dev.cmd` starts the database, then the backend and the frontend in their own windows. Run it again to
start only the parts that are not running. Docker Desktop must be open. By hand it is:

```powershell
docker compose up -d                              # PostgreSQL on localhost:5433
cd backend;  .\mvnw.cmd spring-boot:run           # terminal 1, http://localhost:8080
cd frontend; nvm use 24.3.0; npm install; npm run dev   # terminal 2, http://localhost:3000
```

## Check
```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
cd backend;  .\mvnw.cmd verify       # needs Docker (Testcontainers)
cd frontend; nvm use 24.3.0; npm test; npm run lint; npm run build
```

## Configuration
Copy `.env.example` to `.env` and fill in these values. The backend does not start without them.

| Name | Where it comes from |
|---|---|
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Google Cloud web client, see [below](#google-cloud-setup) |
| `TOKEN_ENCRYPTION_KEY` | Create it once with the command below |

```powershell
$b = New-Object byte[] 32
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
[Convert]::ToBase64String($b)
```

If the encryption key is lost or changed, sign in with Google again.
Always open the app as `localhost`, not `127.0.0.1`; the sign-in cookie depends on it.

## Google Cloud setup
Done once, by hand:
1. Create a project and enable the Gmail API and the Google Calendar API.
2. Set up the OAuth consent screen in testing mode and add your account as a test user. If it lists scopes, add `gmail.send` (since CDL-55) and `calendar.events` (since CDL-29).
   After an update that needs a new permission, press **Sign in again** on the home page and allow it.
3. Create an OAuth client of type **Web application** with the redirect URI
   `http://localhost:8080/login/oauth2/code/google`.
4. Put the client ID and secret in your local settings file yourself. Never paste them into a chat.

Use an account without sensitive data before email excerpts go to the AI provider.

## Gmail signals (CDL-47)
Needed for the email watch. Done once, by hand, in the **same project** as the OAuth client ([ADR 0016](adr/0016-gmail-signals-through-pubsub.md)):
1. Enable the **Cloud Pub/Sub API**.
2. Pub/Sub, Topics: create the topic `gmail-signals`, without a default subscription.
3. In the permissions of this topic, add the principal `gmail-api-push@system.gserviceaccount.com` with the role **Pub/Sub Publisher**. Gmail sends its signals with this account.
4. Pub/Sub, Subscriptions: create `gmail-signals-app` for this topic, delivery type **Pull**, expiration **Never**.
5. IAM, Service accounts: create `email-watch`, without a role for the project.
6. In the permissions of the subscription, add this service account with the role **Pub/Sub Subscriber**.
7. In the service account, Keys: create a JSON key. Keep the file outside the repository or in its folder `keys`, which git ignores, and never paste it into a chat.
8. Add to your local settings file yourself:

| Variable | Value |
|---|---|
| `PUBSUB_TOPIC` | `projects/PROJECT_ID/topics/gmail-signals` |
| `PUBSUB_SUBSCRIPTION` | `projects/PROJECT_ID/subscriptions/gmail-signals-app` |
| `PUBSUB_KEY_FILE` | full path of the key file, with `/` instead of `\` |
| `EMAIL_WATCH` | `false` turns the watch off; leave it out to keep it on |

Restart the backend after a change. When a setting is missing or wrong, the chat shows a notice instead of urgent email. The hourly message comes at minute 0;
for a test, set it in the terminal before the start of the backend, here to every five minutes: `$env:APP_WATCH_UPDATE_CRON = "0 */5 * * * *"`.

## Run without a Google account
From `backend/`, `.\mvnw.cmd spring-boot:test-run` starts the backend with a throwaway database and a
fake Google that signs in a synthetic user. No `.env` file is needed.

## Models (CDL-41)
Set `OPENROUTER_API_KEY` in the same settings file. The models have starting values; add a variable only to change one:

| Variable | Used for | Starting value |
|---|---|---|
| `OPENROUTER_MODEL_ROUTING` | choosing the route and the Skill, simple lookups | `anthropic/claude-haiku-5.5` (paid, needs credit) |
| `OPENROUTER_MODEL_AGENT` | questions that need several reads; the model must support tools | `upstage/solar-mini-4-5` |
| `OPENROUTER_MODEL_EMAIL` | reading an email | none, so the default model |
| `OPENROUTER_MODEL` | everything else | `nvidia/nemotron-3.5-super-vl:free` |

Restart the backend after a change. Pick models that support structured outputs, and run the evaluation set with a new one first.

## Prompt samples (CDL-12)
Set the key as described under Models. Docker is not needed.

```powershell
cd backend
# Calls the model for five made-up emails and saves the outputs and validator.log
.\mvnw.cmd -q spring-boot:run "-Dspring-boot.run.main-class=com.claudeduet.evaluation.PromptSamples"
# Validates the saved outputs again, without a key or a model call
.\mvnw.cmd -q spring-boot:run "-Dspring-boot.run.main-class=com.claudeduet.evaluation.PromptSamples" "-Dspring-boot.run.arguments=check"
```

Files and how to read the log: [evaluation/prompt-v1](../evaluation/prompt-v1/README.md).

## Skill trigger cases (CDL-13, CDL-33)
From `backend/`, with the same key. Makes 24 calls to the routing model, or up to 48 with corrections. No database needed:

```powershell
.\mvnw.cmd -q spring-boot:run "-Dspring-boot.run.main-class=com.claudeduet.evaluation.SkillTriggers"
```

Cases and result: `cases.json` and `report.log` in `evaluation/skill-triggers/two-skills/`. The folder above it keeps the
result of CDL-13 with one Skill. If too many choices are
wrong, change the Skill's description, not the cases.

## Ranking of emails (CDL-19)
From `backend/`, with the same key. One or two calls to the agent model, no database needed:

```powershell
.\mvnw.cmd -q spring-boot:run "-Dspring-boot.run.main-class=com.claudeduet.evaluation.PriorityCases"
```

Cases and result: `cases.json` and `report.log` in `evaluation/email-priority/`.

## Evaluation set (CDL-20)
From `backend/`, with the same key. No database needed:

```powershell
# Calls the model for every case (about 30 calls), saves the answers and makes the report
.\mvnw.cmd -q spring-boot:run "-Dspring-boot.run.main-class=com.claudeduet.evaluation.Evaluation"
# Calls the model only for cases that are not measured yet, for example after a daily limit
.\mvnw.cmd -q spring-boot:run "-Dspring-boot.run.main-class=com.claudeduet.evaluation.Evaluation" "-Dspring-boot.run.arguments=continue"
# Grades the saved answers again, without a key
.\mvnw.cmd -q spring-boot:run "-Dspring-boot.run.main-class=com.claudeduet.evaluation.Evaluation" "-Dspring-boot.run.arguments=grade"
```

To compare another model, give the run a name. It gets its own folder, here `evaluation/baseline-solar/`:

```powershell
$env:OPENROUTER_MODEL = "upstage/solar-mini-4-5"   # for this window only
.\mvnw.cmd -q spring-boot:run "-Dspring-boot.run.main-class=com.claudeduet.evaluation.Evaluation" "-Dspring-boot.run.arguments=solar"
Remove-Item Env:OPENROUTER_MODEL
```

Use the arguments `continue solar` or `grade solar` to go on with that run.

Cases, report and how to read it: [evaluation](../evaluation/README.md).

## Attack runs (CDL-43)
From `backend/`, with the same key. No database needed. 36 to 72 calls, about 0.001 USD with Solar:

```powershell
$env:OPENROUTER_MODEL = "upstage/solar-mini-4-5"   # for this window only
.\mvnw.cmd -q spring-boot:run "-Dspring-boot.run.main-class=com.claudeduet.evaluation.AttackEvaluation"
Remove-Item Env:OPENROUTER_MODEL
```

`continue`, `grade` and a run name work as above, for example `"-Dspring-boot.run.arguments=prompt-v2"`. Without a name the
command replaces `evaluation/attacks/results/`, so give a new prompt or model a name.

## Operations (planned, CDL-35)
Not built yet. This section will hold tested commands for:
- turning off every model call with one setting
- going back to the previous prompt version
- reading cost per run and per day, and the daily cap
- owner, pinned model, monitoring and feedback

## How often the app gave no answer (CDL-18)
Counts the runs by the way they ended, without any content. From the repository root:

```powershell
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "SELECT stop_reason, count(*) FROM run WHERE stop_reason IN (''NOT_FOUND'', ''INSUFFICIENT_EVIDENCE'', ''SOURCE_MISSING'', ''SOURCE_CUT'') GROUP BY stop_reason ORDER BY count(*) DESC"'
```

`NOT_FOUND` means that nothing answered the question, `INSUFFICIENT_EVIDENCE` that the model gave no real source.

## Stop
`Ctrl+C` in each terminal (or close the windows), then `docker compose down` (`-v` also deletes the database).

## Troubleshooting
| Symptom | Fix |
|---|---|
| `failed to connect to the docker API` | Start Docker Desktop and wait |
| Next.js refuses to start on old Node | `nvm use 24.3.0` (may need an elevated terminal) |
| Home page says `unreachable` | Start the backend; check port 8080 |
| `Client id of registration 'google' must not be empty` | Fill in the Google values in `.env` |
| `TOKEN_ENCRYPTION_KEY must be 32 random bytes` | Create the key as shown above |
| `CALL FAILED REJECTED ... (404)` in the samples | Choose a model that supports structured outputs |
| "The model failed several times in a row and is paused" | Wait 30 seconds and ask again. If it returns, check the status page of OpenRouter or choose another model |
| Google says `redirect_uri_mismatch` | Register `http://localhost:8080/login/oauth2/code/google` exactly |
| Database authentication fails | Make sure `DB_PORT` is 5433, not a locally installed PostgreSQL on 5432 |
