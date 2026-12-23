# Research: Google Connectors and Tool Access

**Date**: 2026-12-23. Versions and class names were checked on Maven Central, in the published jars or in
the linked docs. Items marked *(verify)* are confirmed by a test during implementation.

## R1. Google sign-in
- **Decision**: Spring Security OAuth2 client (`spring-boot-starter-security-oauth2-client`), code flow
  with PKCE *(verify)*. Request `access_type=offline`. Send `prompt=consent` only when there is no
  usable refresh token or a scope is missing.
- **Rationale**: Google returns a refresh token [only on the first
  authorization](https://developers.google.com/identity/protocols/oauth2/web-server) unless consent is
  forced. This keeps later sign-ins to about one click. If a sign-in returns no refresh token, the
  stored one is kept.
- **Alternatives**: always forcing consent (annoying); a hand-written flow (more security code).

## R2. What the browser session holds
- **Decision**: after sign-in, replace Spring's Google login object with a small principal
  (user ID and email) before the session is saved for later use.
- **Rationale**: Spring Session stores session contents in the database without encryption, and the
  default login object contains Google's ID token. This would break FR-004.
- **Alternatives**: encrypting whole sessions (more to maintain).

## R3. Seven days since last use
- **Decision**: Spring Session JDBC (`spring-boot-starter-session-jdbc`) with a 7-day inactivity limit
  **checked on the server**. The cookie itself gets a longer life (400 days).
- **Rationale**: Spring Session sends the cookie only when a session ID is new, so a 7-day cookie would
  end 7 days after sign-in, not after last use. An old cookie is worthless once the server session
  expires. Cookie is `HttpOnly`, `SameSite=Lax` (`Strict` would break the return from Google).
- **Alternatives**: rewriting the cookie on each request (the frontend would have to relay it).

## R4. Encrypting the refresh token
- **Decision**: Spring Security's `AesBytesEncryptor`, AES-256-GCM, random IV, 32-byte key from
  `TOKEN_ENCRYPTION_KEY`. Access tokens stay in memory only. A missing or invalid key stops startup
  with a clear message.
- **Rationale**: no custom cryptography; a database copy alone reveals nothing usable.
- **Consequence**: losing the key means connecting again. Key rotation is out of scope.

## R5. One account, and disconnecting
- **Decision**: a database constraint allows one stored connection. A different Google account is
  rejected and its new token is revoked. Disconnect deletes locally first, then calls
  `POST https://oauth2.googleapis.com/revoke`, then reports whether Google confirmed.
- **Rationale**: local deletion must succeed even if Google is unreachable (FR-021). Google says
  revoking may take some time to take full effect.

## R6. Browser, frontend and backend
- **Decision**: only the sign-in redirects go from the browser to the backend. All other calls go
  through the Next.js server, which forwards the session cookie. Sign out and disconnect are server
  actions that also send the backend's CSRF token.
- **Rationale**: cookies on `localhost` are shared between ports, so no CORS is needed and the Day 1
  rule stays. The same sharing means `SameSite` does not stop another local port, so CSRF stays on.
- **Consequence**: always open the app as `localhost`, never `127.0.0.1`.

## R7. Reading Gmail and Calendar
- **Decision**: Google's Java clients, as in the brief: `google-api-services-gmail`
  `v1-rev20261201-2.9.4` and `google-api-services-calendar` `v3-rev20261207-2.9.4`.
- **Gmail**: the app builds the search text; every word and sender is quoted so operators are plain
  text. Dates are sent as epoch seconds, because Gmail reads plain dates as [midnight
  PST](https://developers.google.com/workspace/gmail/api/guides/filtering). A search returns only IDs,
  so each result needs one more call (at most 21 per search). Spam and Trash are excluded, and their
  labels are checked again when a message is opened.
- **Calendar**: `calendar.events.readonly` is [sufficient for
  listing](https://developers.google.com/workspace/calendar/api/v3/reference/events/list). Recurring
  events are expanded, sorted by start, cancelled events left out.

## R8. Time limits and retries
- **Decision**: 5 s to connect, 10 s per request, 30 s per tool call. At most 2 retries for timeouts,
  `429` and `5xx`, with backoff and jitter, honouring `Retry-After` within the 30 s. Only the connector
  retries; the tool layer never does. `401`/`403` permission errors are not retried; `403` rate-limit
  errors count as temporary.
- **Rationale**: one retry owner avoids multiplied attempts.

## R9. MCP transport
- **Decision**: MCP Java SDK `2.2.1` (uses Jackson 3, as Spring Boot 4 does). The server runs inside
  the backend over Streamable HTTP at `/mcp`, on the loopback address. The backend's own client is the
  only caller and proves it with a random secret created at each start and kept in memory.
- **Rationale**: STDIO needs a second process that would also need the database and encryption key.
  This keeps one process while still using the real protocol.
- **Alternatives**: STDIO (above); direct Java calls (no MCP evidence for the evaluation gateway).
- The SDK [checks arguments against the tool
  schema](https://java.sdk.modelcontextprotocol.io/latest/server/) by default. The host checks first,
  for clearer messages, and rules a schema cannot express, such as date order, are checked in code.

## R10. Testing without Google
- **Decision**: a small fake Google server using the JDK's built-in HTTP server: sign-in keys, token,
  revoke, Gmail and Calendar. PostgreSQL through Testcontainers as today. Live reads are a separate
  test group, off by default, that prints only counts.
- **Alternatives**: WireMock (its latest release is a beta, and it adds a dependency).
