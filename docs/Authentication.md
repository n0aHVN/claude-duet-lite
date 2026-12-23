# Authentication

How signing in with Google works, from the simple picture down to classes and tables. Ticket: CDL-8.
Code: `backend/src/main/java/com/claudeduet/` and `frontend/`. Related: [API](05-api-spec.md),
[security](06-security.md), [data model](04-data-model.md).

## 1. Simple picture

```mermaid
sequenceDiagram
    actor U as You
    participant B as Browser (screen)
    participant S as Backend (Java, your PC)
    participant G as Google

    Note over U,G: First sign-in
    U->>B: Click "Sign in with Google"
    B->>S: 1. I want to sign in
    S-->>B: 2. Go to Google
    B->>G: 3. Type password, click Allow
    G-->>B: 4. Go back, with a one-time CODE
    B->>S: Here is the CODE
    S->>G: 5. CODE + client secret
    G-->>S: 6. Tokens (the keys)
    Note right of S: Save encrypted tokens<br/>and session in database
    S-->>B: 7. Session cookie (the ticket)
    B-->>U: "Connected"

    Note over U,G: Next day
    U->>B: Open the app
    B->>S: Show the cookie
    Note right of S: Find session,<br/>read stored tokens
    S->>G: Read mail and calendar with token
    G-->>S: Your data
    S-->>B: Results
    B-->>U: Show results
```

The sections below add two things that this picture leaves out: the Next.js server, which sits between
the browser and the backend when a page loads, and the session that starts already at step 2.

## 2. Classes and what they talk to

```mermaid
flowchart TB
    subgraph FE["Frontend, port 3000"]
        Card["ConnectionCard.tsx<br/>shows the card"]
        Actions["actions.ts<br/>sign out, disconnect"]
        Api["api.ts<br/>calls the backend"]
        Card --> Api
        Actions --> Api
    end

    subgraph BE["Backend, port 8080"]
        Config["SecurityConfig<br/>who may call what"]
        Controller["ConnectionController<br/>/api endpoints"]
        Handler["GoogleSignInHandler<br/>finishes a sign-in"]
        Clients["RequestAuthorizedClients<br/>holds tokens for one request"]
        Service["GoogleConnectionService<br/>connection rules"]
        Access["GoogleAccessTokens<br/>access token, memory only"]
        TokenClient["GoogleTokenClient<br/>refresh and revoke"]
        Cipher["TokenCipher<br/>AES-256-GCM"]
        UserRepo["AppUserRepository"]
        CredRepo["OAuthCredentialRepository"]
        SessionRepo["Spring Session"]
    end

    subgraph DB["PostgreSQL, port 5433"]
        T1[("app_user")]
        T2[("oauth_credential")]
        T3[("spring_session<br/>spring_session_attributes")]
    end

    Google["Google"]

    Api --> Config
    Config --> Controller
    Config --> Handler
    Config --> Clients
    Config --> Service
    Handler --> Clients
    Handler --> Service
    Handler --> SessionRepo
    Controller --> Service
    Access --> Service
    Access --> TokenClient
    Service --> Cipher
    Service --> TokenClient
    Service --> UserRepo
    Service --> CredRepo
    Service --> SessionRepo
    UserRepo --> T1
    CredRepo --> T2
    SessionRepo --> T3
    TokenClient --> Google
```

Small supporting classes: `SessionUser` (user ID and email kept in the session),
`AccountMismatchException` (another account is already connected) and `GoogleAccessException` (no usable
access token: `REAUTH_REQUIRED` or `UNAVAILABLE`).

## 3. Tables

```mermaid
erDiagram
    app_user ||--o| oauth_credential : "has at most one"
    app_user ||..o{ spring_session : "principal_name = id"
    spring_session ||--o{ spring_session_attributes : contains

    app_user {
        uuid id PK
        text google_subject UK "Google's fixed user ID"
        text email "display only"
        timestamptz created_at
    }
    oauth_credential {
        uuid user_id PK, FK
        boolean singleton UK "always true, so one row at most"
        bytea encrypted_refresh_token
        text granted_scopes
        text status "ACTIVE or REAUTH_REQUIRED"
        timestamptz connected_at
        timestamptz updated_at
    }
    spring_session {
        char primary_id PK
        char session_id UK "matches the cookie"
        bigint creation_time
        bigint last_access_time
        int max_inactive_interval "7 days"
        bigint expiry_time
        varchar principal_name "empty until signed in"
    }
    spring_session_attributes {
        char session_primary_id PK, FK
        varchar attribute_name PK
        bytea attribute_bytes "SessionUser, CSRF token"
    }
```

The dotted line is a match by value, not a foreign key.

## 4. Sign in, part 1: going to Google

```mermaid
sequenceDiagram
    actor U as You
    participant B as Browser
    participant F as Spring Security<br/>redirect filter
    participant C as SecurityConfig<br/>request resolver
    participant S as GoogleConnection<br/>Service
    participant D as PostgreSQL
    participant G as Google

    U->>B: Click "Sign in with Google"
    B->>F: GET /oauth2/authorization/google
    F->>C: Build the Google address
    C->>S: needsConsent()
    S->>D: SELECT oauth_credential
    S-->>C: true if missing, inactive, lacking a permission or unreadable
    Note right of C: Adds access_type=offline,<br/>and prompt=consent if true
    F->>D: INSERT spring_session with state,<br/>nonce and PKCE verifier
    F-->>B: 302 to Google + SESSION cookie
    B->>G: Open the Google sign-in page
    U->>G: Password, tick Gmail and Calendar
    G-->>B: 302 to /login/oauth2/code/google<br/>with code and state
```

- **state** proves that the answer belongs to the request this browser started.
- **nonce** ties Google's ID token to this sign-in.
- **PKCE verifier** makes a stolen code useless to anyone else.

## 5. Sign in, part 2: coming back

```mermaid
sequenceDiagram
    participant B as Browser
    participant F as Spring Security<br/>login filter
    participant R as RequestAuthorized<br/>Clients
    participant H as GoogleSignIn<br/>Handler
    participant S as GoogleConnection<br/>Service
    participant K as TokenCipher
    participant D as PostgreSQL
    participant G as Google

    B->>F: GET /login/oauth2/code/google<br/>code, state, SESSION cookie
    F->>D: Load session, compare state
    F->>G: code + client secret + PKCE verifier
    G-->>F: ID token, access token, refresh token, scopes
    F->>F: Check ID token signature and nonce
    F->>R: saveAuthorizedClient(tokens)
    Note right of R: This request only,<br/>never stored
    F->>H: onAuthenticationSuccess()
    H->>R: get(request)
    H->>S: connect(subject, email, refreshToken, scopes)

    rect rgba(120, 120, 120, 0.15)
        Note over S,D: One database transaction
        S->>D: SELECT app_user by google_subject
        S->>D: SELECT oauth_credential
        alt Another account is connected
            S-->>H: AccountMismatchException
        else Same account or first sign-in
            S->>K: encrypt(refreshToken)
            K-->>S: encrypted bytes
            S->>D: INSERT or UPDATE app_user
            S->>D: INSERT or UPDATE oauth_credential, ACTIVE
            S-->>H: AppUser
        end
    end

    alt Saved
        H->>H: Replace Google's login object with SessionUser
        H->>D: Save session, principal_name = user ID
        H-->>B: 302 to localhost:3000 + new SESSION cookie
    else Account mismatch
        H->>S: revokeUnused(token)
        S->>G: Cancel the new access
        H->>D: Delete session
        H-->>B: 302 to /?error=account_mismatch
    end
```

Google sends a refresh token only when it asked for consent. Without one, the stored token is kept.

## 6. Loading the page

```mermaid
sequenceDiagram
    participant B as Browser
    participant N as Next.js server<br/>ConnectionCard, api.ts
    participant F as Spring Security
    participant C as Connection<br/>Controller
    participant S as GoogleConnection<br/>Service
    participant D as PostgreSQL

    B->>N: GET localhost:3000 + SESSION cookie
    N->>F: GET /api/connection + same cookie
    F->>D: SELECT spring_session by session_id
    alt No session, or unused for more than 7 days
        F->>C: connection(user = null)
        C-->>N: signedIn = false
        N-->>B: Page with "Sign in with Google"
    else Valid session
        F->>D: UPDATE last_access_time
        F->>C: connection(SessionUser)
        C->>S: find(userId)
        S->>D: SELECT oauth_credential
        C-->>N: email, status, gmail, calendar, CSRF token
        N-->>B: Page with "Connected as ..."
    end
```

The cookie is sent to both ports because browsers do not separate cookies by port. The 7 days are counted
from the last use, on the server.

## 7. Getting an access token for Gmail or Calendar

`GoogleAccessTokens` is built and tested. The Gmail and Calendar connectors that call it come with CDL-9
and CDL-10.

```mermaid
sequenceDiagram
    participant X as Gmail or Calendar<br/>connector (planned)
    participant A as GoogleAccess<br/>Tokens
    participant S as GoogleConnection<br/>Service
    participant T as GoogleToken<br/>Client
    participant D as PostgreSQL
    participant G as Google

    X->>A: forUser(userId)
    A->>S: find(userId)
    S->>D: SELECT oauth_credential
    alt Not connected or REAUTH_REQUIRED
        A-->>X: GoogleAccessException REAUTH_REQUIRED
    else Cached token valid for over 1 minute
        A-->>X: access token from memory
    else New token needed
        A->>S: refreshToken(credential)
        S-->>A: decrypted by TokenCipher
        A->>T: refresh(refreshToken)
        T->>G: POST token endpoint
        alt Google accepts
            G-->>T: access token, about 1 hour
            T-->>A: AccessToken
            A->>S: Still connected?
            A-->>X: access token, now cached
        else invalid_grant
            T-->>A: REAUTH_REQUIRED
            A->>S: requireReauth(userId, asOf)
            S->>D: UPDATE status = REAUTH_REQUIRED
            A-->>X: GoogleAccessException REAUTH_REQUIRED
        else Google unreachable
            A-->>X: GoogleAccessException UNAVAILABLE
        end
    end
```

## 8. Sign out and disconnect

```mermaid
sequenceDiagram
    actor U as You
    participant N as Next.js server<br/>actions.ts, api.ts
    participant C as Connection<br/>Controller
    participant S as GoogleConnection<br/>Service
    participant D as PostgreSQL
    participant G as Google

    Note over U,G: Sign out keeps the connection
    U->>N: Click "Sign out"
    N->>C: GET /api/connection, for the CSRF token
    N->>C: POST /api/session/sign-out + CSRF token
    C->>D: DELETE this session
    N-->>U: Cookie removed, signed-out page

    Note over U,G: Disconnect removes everything
    U->>N: Click "Disconnect Google"
    N->>C: GET /api/connection, for the CSRF token
    N->>C: DELETE /api/connection + CSRF token
    C->>S: disconnect(userId)
    S->>D: SELECT oauth_credential, then decrypt
    S->>D: DELETE oauth_credential
    S->>D: DELETE all sessions of this user
    S->>G: Revoke the refresh token
    G-->>S: Confirmed, or no answer
    C-->>N: googleRevoked = true or false
    N-->>U: Cookie removed, result shown
```

The local keys are deleted before Google is asked, so disconnecting works even when Google is down. The
`app_user` row stays, because run history belongs to it.

## 9. Where each secret lives

| Item | Browser | Backend memory | Database |
|---|---|---|---|
| Google password | Typed on Google's page only | Never | Never |
| Client secret, encryption key | Never | Yes, from the environment file | Never |
| ID token | Never | During the sign-in request | Never |
| Access token | Never | Until about 1 hour | Never |
| Refresh token | Never | Only while in use | Encrypted |
| Session ID | `SESSION` cookie, hidden from page scripts | While handling a request | Yes |

## 10. When something goes wrong

| Case | Handled by | You see |
|---|---|---|
| You click Cancel at Google | `GoogleSignInHandler` | `/?error=access_denied` |
| Wrong state, code or client secret | Spring Security, then `GoogleSignInHandler` | `/?error=sign_in_failed` |
| Another account is connected | `GoogleConnectionService.connect` | `/?error=account_mismatch` |
| Calendar was not ticked | `ConnectionController` compares the scopes | Calendar missing |
| Access expired or cancelled at Google | `GoogleAccessTokens`, on its next refresh | "Sign in again" |
| API call without a session | `SecurityConfig` | `401 NOT_SIGNED_IN` |
| Signed in, but no valid CSRF token | `SecurityConfig` | `403 FORBIDDEN` |
