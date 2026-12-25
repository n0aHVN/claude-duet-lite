# Research: Simple chat page

## R1. Where the page is
- **Decision**: `/chat`. The start page keeps the Google connection and links to it.
- **Rationale**: the backend returns to the start page after sign-in and shows its errors there; that stays as it is.
- **Alternatives considered**: chat on the start page (mixes sign-in errors with the conversation; CDL-26 may still move it).

## R2. How the browser sends a request
- **Decision**: a server function called from the client component. It reads the session cookie, gets the CSRF token and calls
  the backend, like sign-out does today.
- **Rationale**: no cross-origin setup, and no token or backend address in browser code. Next.js also checks the origin.
- **Alternatives considered**: calling the backend from the browser (needs CORS and a token in the page); a route handler
  (more code for the same result).
- **Rule**: the function can be called without the page, so it checks its input again and returns a result instead of throwing.

## R3. Time limit
- **Decision**: 150 seconds for starting a run; other calls keep 20 seconds.
- **Rationale**: a run is at most two model calls of 5 seconds to connect and 60 to read. If the server gave up earlier, the
  user would see an error although the run ended.
- **Later**: CDL-15 and CDL-16 make runs longer. CDL-26 then replaces waiting by polling.

## R4. State of the conversation
- **Decision**: one reducer in `lib/conversation.ts` with pure functions; React's `useReducer` holds the state.
- **Rationale**: "is this an answer?" and "may this be sent?" are rules with several cases, and pure functions are easy to test.
- **Alternatives considered**: `useActionState` (hides the state in the form call; harder to test); a state library (not needed).

## R5. Tests without a new library
- **Decision**: `node --test` with Node 24, which runs TypeScript files directly. `tsconfig.json` allows the `.ts` ending in
  imports, because Node needs it.
- **Alternatives considered**: Vitest and Testing Library (four or more new packages for one page).
- **Browser check**: a script outside the repository starts the built page with a stand-in backend and looks at each state.

## R6. Untrusted text
- **Decision**: replies are React text nodes with kept line breaks. No Markdown, no HTML, no clickable links.
- **Rationale**: React escapes text. A link in an email could lead the user to a harmful page.
