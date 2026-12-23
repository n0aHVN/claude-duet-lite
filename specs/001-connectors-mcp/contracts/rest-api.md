# Contract: REST and sign-in

The backend is `http://localhost:8080` and the frontend `http://localhost:3000`.

| Method and path | Called by | Result |
|---|---|---|
| `GET /oauth2/authorization/google` | Browser | Redirect to Google |
| `GET /login/oauth2/code/google` | Browser, from Google | Creates the session, then redirects to the frontend |
| `GET /api/connection` | Next.js server | `200`, see below |
| `POST /api/session/sign-out` | Next.js server | `204`; ends this session, keeps the connection |
| `DELETE /api/connection` | Next.js server | `200 {"googleRevoked": true}`; ends all sessions |
| `GET /actuator/health` | Anyone local | `200` |

- Anything else under `/api` needs a session, otherwise `401 {"code":"NOT_SIGNED_IN"}`.
- `POST` and `DELETE` also need the CSRF token, otherwise `403`.
- `/mcp` accepts only the backend's own client, otherwise `401`.

## `GET /api/connection`

Not signed in: `{"signedIn": false}`

```json
{
  "signedIn": true,
  "email": "user@example.com",
  "status": "ACTIVE",
  "gmail": "GRANTED",
  "calendar": "MISSING",
  "csrf": { "header": "X-CSRF-TOKEN", "token": "..." }
}
```

`googleRevoked: false` means the stored keys are gone but the user should also remove access in their
Google account.

## Failed sign-in

Redirects to `http://localhost:3000/?error=<code>`:

| Code | Meaning |
|---|---|
| `access_denied` | The user declined |
| `account_mismatch` | Another Google account is connected; disconnect it first |
| `sign_in_failed` | Anything else; details in the log, without tokens |
